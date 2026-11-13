package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;

import ci.tmk.partenaire.application.domain.auth.CodeOtp;
import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.auth.ParametresAuthentification;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.auth.EmpreinteOtp;
import ci.tmk.partenaire.application.ports.auth.KeycloakAdminPort;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.ports.persistence.CodeOtpRepository;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;

/**
 * Vérifie un code de connexion puis émet les jetons du compte. Le realm est celui de VTC Manager : un chauffeur
 * qui y a déjà un compte le garde ; sinon le compte est créé à la première connexion (nom d'utilisateur au
 * format VTC, {@code 2250701020304}). Les rôles CHAUFFEUR et/ou PROSPECTEUR sont ceux du client Partenaire.
 * <p>
 * Les jetons viennent d'un échange de jetons (impersonation) : le mot de passe éventuel du compte n'est jamais
 * touché, la connexion par code et celle par mot de passe coexistent.
 */
public class VerifierCodeOtpUseCase {

    private final CompteMobileRepository comptes;
    private final CodeOtpRepository codes;
    private final EmpreinteOtp empreintes;
    private final KeycloakAdminPort admin;
    private final KeycloakAuthPort keycloak;
    private final ParametresAuthentification conf;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public VerifierCodeOtpUseCase(CompteMobileRepository comptes, CodeOtpRepository codes, EmpreinteOtp empreintes,
                                  KeycloakAdminPort admin, KeycloakAuthPort keycloak, ParametresAuthentification conf,
                                  ExecuteurTransactionnel transaction, Clock horloge) {
        this.comptes = comptes;
        this.codes = codes;
        this.empreintes = empreintes;
        this.admin = admin;
        this.keycloak = keycloak;
        this.conf = conf;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public Jetons executer(String telephoneSaisi, String code) {
        String telephone = Telephones.normaliserIvoirien(telephoneSaisi);
        // L'issue est validée en base avant de lever l'erreur : un essai manqué reste décompté.
        Issue issue = transaction.executer(() -> verifier(telephone, code));
        if (issue.refus() != null) {
            throw issue.refus();
        }
        CompteMobile compte = issue.compte();
        String keycloakUserId = compte.keycloakUserId();
        if (keycloakUserId == null) {
            // Compte partagé avec VTC Manager s'il existe déjà (même realm, même nom d'utilisateur).
            String nomUtilisateur = Telephones.identifiantKeycloak(telephone);
            keycloakUserId = admin.idParNomUtilisateur(nomUtilisateur)
                    .orElseGet(() -> admin.creerCompteMobile(nomUtilisateur, compte.prenom(), compte.nom()));
            String id = keycloakUserId;
            transaction.executer(() -> comptes.lierKeycloak(telephone, id));
        }
        // Les rôles suivent la situation du moment (un chauffeur peut devenir prospecteur).
        admin.attribuerRoles(keycloakUserId, compte.roles());
        return keycloak.emettrePour(keycloakUserId);
    }

    private record Issue(CompteMobile compte, AuthentificationRefuseeException refus) {
    }

    private Issue verifier(String telephone, String code) {
        CodeOtp otp = telephone == null ? null : codes.dernierActif(telephone).orElse(null);
        if (otp == null || !otp.utilisable(horloge.instant(), conf.tentativesMax())) {
            return new Issue(null, new AuthentificationRefuseeException("CODE_EXPIRE",
                    "Code invalide ou expiré. Demandez un nouveau code."));
        }
        if (code == null || !empreintes.correspond(code.trim(), otp.empreinte())) {
            codes.enregistrerTentative(otp.id(), otp.tentatives() + 1);
            return new Issue(null, new AuthentificationRefuseeException("CODE_INCORRECT", "Code incorrect."));
        }
        codes.consommer(otp.id());
        return comptes.eligible(telephone).map(c -> new Issue(c, null))
                .orElseGet(() -> new Issue(null, new AuthentificationRefuseeException("COMPTE_INACTIF",
                        "Aucun compte actif n'est associé à ce numéro.")));
    }
}
