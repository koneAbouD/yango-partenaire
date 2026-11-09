package ci.tmk.keycloak.otp;

import java.util.Map;

import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.AuthenticationFlowError;
import org.keycloak.authentication.Authenticator;
import org.keycloak.models.AuthenticatorConfigModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.sessions.AuthenticationSessionModel;

/**
 * Connexion chauffeur / prospecteur par numéro de téléphone puis code reçu par SMS (section 7).
 * <p>
 * Étape 1 : saisie du téléphone, recherche de l'utilisateur par l'attribut {@code telephone}. Pour ne pas
 * révéler quels numéros existent, l'écran du code est affiché dans tous les cas.<br>
 * Étape 2 : saisie du code, avec durée de validité et nombre d'essais limités.
 */
public class SmsOtpAuthenticator implements Authenticator {

    static final String ATTRIBUT_TELEPHONE = "telephone";

    private static final Logger LOG = Logger.getLogger(SmsOtpAuthenticator.class);
    private static final String NOTE_UTILISATEUR = "otp-sms-utilisateur";
    private static final String NOTE_EMPREINTE = "otp-sms-empreinte";
    private static final String NOTE_SEL = "otp-sms-sel";
    private static final String NOTE_EXPIRATION = "otp-sms-expiration";
    private static final String NOTE_ESSAIS = "otp-sms-essais";
    private static final String NOTE_TELEPHONE = "otp-sms-telephone";
    private static final String GABARIT_TELEPHONE = "login-sms-telephone.ftl";
    private static final String GABARIT_CODE = "login-sms-code.ftl";

    @Override
    public void authenticate(AuthenticationFlowContext context) {
        context.challenge(context.form().createForm(GABARIT_TELEPHONE));
    }

    @Override
    public void action(AuthenticationFlowContext context) {
        MultivaluedMap<String, String> formulaire = context.getHttpRequest().getDecodedFormParameters();
        if (formulaire.containsKey("renvoyer")) {
            AuthenticationSessionModel session = context.getAuthenticationSession();
            String telephone = session.getAuthNote(NOTE_TELEPHONE);
            if (telephone != null) {
                envoyerCode(context, telephone);
                return;
            }
        }
        if (formulaire.containsKey("code")) {
            verifierCode(context, formulaire.getFirst("code"));
        } else {
            demanderCode(context, formulaire.getFirst("telephone"));
        }
    }

    private void demanderCode(AuthenticationFlowContext context, String saisi) {
        String telephone = CodeOtp.normaliserTelephone(saisi);
        if (telephone == null) {
            Response ecran = context.form().setError("smsTelephoneInvalide").createForm(GABARIT_TELEPHONE);
            context.failureChallenge(AuthenticationFlowError.INVALID_USER, ecran);
            return;
        }
        envoyerCode(context, telephone);
    }

    private void envoyerCode(AuthenticationFlowContext context, String telephone) {
        Configuration conf = Configuration.de(context.getAuthenticatorConfig());
        AuthenticationSessionModel session = context.getAuthenticationSession();
        UserModel utilisateur = trouverUtilisateur(context.getSession(), context.getRealm(), telephone);

        String code = CodeOtp.generer(conf.longueur());
        String sel = CodeOtp.sel();
        session.setAuthNote(NOTE_TELEPHONE, telephone);
        session.setAuthNote(NOTE_SEL, sel);
        session.setAuthNote(NOTE_EMPREINTE, CodeOtp.empreinte(code, sel));
        session.setAuthNote(NOTE_EXPIRATION, Long.toString(System.currentTimeMillis() + conf.dureeValiditeSecondes() * 1000L));
        session.setAuthNote(NOTE_ESSAIS, "0");
        if (utilisateur != null && utilisateur.isEnabled()) {
            session.setAuthNote(NOTE_UTILISATEUR, utilisateur.getId());
            try {
                conf.envoyeur().envoyer(telephone, conf.message().formatted(code, conf.dureeValiditeSecondes() / 60));
            } catch (RuntimeException e) {
                LOG.errorf(e, "Envoi du code SMS impossible");
                Response ecran = context.form().setError("smsEnvoiImpossible").createForm(GABARIT_TELEPHONE);
                context.failureChallenge(AuthenticationFlowError.INTERNAL_ERROR, ecran);
                return;
            }
        } else {
            session.removeAuthNote(NOTE_UTILISATEUR);
        }
        context.challenge(context.form().setAttribute("telephone", masquer(telephone)).createForm(GABARIT_CODE));
    }

    private void verifierCode(AuthenticationFlowContext context, String saisi) {
        Configuration conf = Configuration.de(context.getAuthenticatorConfig());
        AuthenticationSessionModel session = context.getAuthenticationSession();
        String expiration = session.getAuthNote(NOTE_EXPIRATION);
        int essais = Integer.parseInt(valeurOu(session.getAuthNote(NOTE_ESSAIS), "0")) + 1;
        session.setAuthNote(NOTE_ESSAIS, Integer.toString(essais));

        if (expiration == null || System.currentTimeMillis() > Long.parseLong(expiration)) {
            recommencer(context, "smsCodeExpire", AuthenticationFlowError.EXPIRED_CODE);
            return;
        }
        if (essais > conf.essaisMax()) {
            recommencer(context, "smsTropDEssais", AuthenticationFlowError.INVALID_CREDENTIALS);
            return;
        }
        String utilisateurId = session.getAuthNote(NOTE_UTILISATEUR);
        boolean valide = CodeOtp.verifier(saisi, session.getAuthNote(NOTE_SEL), session.getAuthNote(NOTE_EMPREINTE));
        if (!valide || utilisateurId == null) {
            Response ecran = context.form().setError("smsCodeInvalide")
                    .setAttribute("telephone", masquer(session.getAuthNote(NOTE_TELEPHONE)))
                    .createForm(GABARIT_CODE);
            context.failureChallenge(AuthenticationFlowError.INVALID_CREDENTIALS, ecran);
            return;
        }
        UserModel utilisateur = context.getSession().users().getUserById(context.getRealm(), utilisateurId);
        if (utilisateur == null || !utilisateur.isEnabled()) {
            recommencer(context, "smsCodeInvalide", AuthenticationFlowError.USER_DISABLED);
            return;
        }
        nettoyer(session);
        context.setUser(utilisateur);
        context.success();
    }

    private void recommencer(AuthenticationFlowContext context, String erreur, AuthenticationFlowError type) {
        nettoyer(context.getAuthenticationSession());
        context.failureChallenge(type, context.form().setError(erreur).createForm(GABARIT_TELEPHONE));
    }

    private static void nettoyer(AuthenticationSessionModel session) {
        for (String note : new String[] {NOTE_UTILISATEUR, NOTE_EMPREINTE, NOTE_SEL, NOTE_EXPIRATION, NOTE_ESSAIS,
                NOTE_TELEPHONE}) {
            session.removeAuthNote(note);
        }
    }

    private static UserModel trouverUtilisateur(KeycloakSession session, RealmModel realm, String telephone) {
        return session.users()
                .searchForUserByUserAttributeStream(realm, ATTRIBUT_TELEPHONE, telephone)
                .findFirst()
                .orElse(null);
    }

    static String masquer(String telephone) {
        if (telephone == null || telephone.length() < 4) {
            return "";
        }
        return "•".repeat(telephone.length() - 4) + telephone.substring(telephone.length() - 4);
    }

    private static String valeurOu(String valeur, String defaut) {
        return valeur == null ? defaut : valeur;
    }

    @Override
    public boolean requiresUser() {
        return false;
    }

    @Override
    public boolean configuredFor(KeycloakSession session, RealmModel realm, UserModel user) {
        return true;
    }

    @Override
    public void setRequiredActions(KeycloakSession session, RealmModel realm, UserModel user) {
    }

    @Override
    public void close() {
    }

    record Configuration(int longueur, int dureeValiditeSecondes, int essaisMax, String message, EnvoyeurSms envoyeur) {

        static Configuration de(AuthenticatorConfigModel modele) {
            Map<String, String> c = modele == null || modele.getConfig() == null ? Map.of() : modele.getConfig();
            int longueur = entier(c, SmsOtpAuthenticatorFactory.LONGUEUR, 6);
            int duree = entier(c, SmsOtpAuthenticatorFactory.DUREE_VALIDITE, 300);
            int essais = entier(c, SmsOtpAuthenticatorFactory.ESSAIS_MAX, 3);
            String message = c.getOrDefault(SmsOtpAuthenticatorFactory.MESSAGE,
                    "Votre code de connexion Partenaire : %s (valable %d min).");
            EnvoyeurSms envoyeur = "HTTP".equalsIgnoreCase(c.get(SmsOtpAuthenticatorFactory.FOURNISSEUR))
                    ? new EnvoyeurSmsHttp(c.get(SmsOtpAuthenticatorFactory.URL),
                    c.get(SmsOtpAuthenticatorFactory.JETON), c.getOrDefault(SmsOtpAuthenticatorFactory.EXPEDITEUR, "PARTENAIRE"))
                    : new EnvoyeurSmsJournal();
            return new Configuration(longueur, duree, essais, message, envoyeur);
        }

        private static int entier(Map<String, String> c, String cle, int defaut) {
            try {
                return c.containsKey(cle) ? Integer.parseInt(c.get(cle).trim()) : defaut;
            } catch (NumberFormatException e) {
                return defaut;
            }
        }
    }
}
