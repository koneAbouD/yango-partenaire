package ci.tmk.partenaire.application.usecases.auth;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.CodeOtp;
import ci.tmk.partenaire.application.domain.auth.ParametresAuthentification;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.auth.EmpreinteOtp;
import ci.tmk.partenaire.application.ports.auth.EnvoyeurOtp;
import ci.tmk.partenaire.application.ports.persistence.CodeOtpRepository;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Envoi d'un code de connexion par WhatsApp à un chauffeur ou un prospecteur.
 * <p>
 * Anti-énumération : la réponse est la même que le numéro ait un compte ou non ; le plafond d'envois par heure
 * s'applique dans les deux cas. Le code n'est conservé que sous forme d'empreinte, et l'envoi se fait hors
 * transaction.
 */
public class DemanderCodeOtpUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(DemanderCodeOtpUseCase.class);
    private static final SecureRandom ALEA = new SecureRandom();

    private final CompteMobileRepository comptes;
    private final CodeOtpRepository codes;
    private final EmpreinteOtp empreintes;
    private final EnvoyeurOtp envoyeur;
    private final ParametresAuthentification conf;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public DemanderCodeOtpUseCase(CompteMobileRepository comptes, CodeOtpRepository codes, EmpreinteOtp empreintes,
                                  EnvoyeurOtp envoyeur, ParametresAuthentification conf,
                                  ExecuteurTransactionnel transaction, Clock horloge) {
        this.comptes = comptes;
        this.codes = codes;
        this.empreintes = empreintes;
        this.envoyeur = envoyeur;
        this.conf = conf;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public void executer(String telephoneSaisi) {
        conf.exigerActif();
        String telephone = Telephones.normaliserIvoirien(telephoneSaisi);
        if (telephone == null) {
            throw new ExceptionMetier("TELEPHONE_INVALIDE", "Numéro attendu : 10 chiffres, par exemple 07 00 00 00 00");
        }
        Instant maintenant = horloge.instant();
        String code = transaction.executer(() -> {
            if (codes.compterEmisDepuis(telephone, maintenant.minusSeconds(3600)) >= conf.envoisParHeure()) {
                throw new ExceptionMetier("TROP_DE_DEMANDES",
                        "Trop de demandes de code. Réessayez dans quelques minutes.");
            }
            String nouveau = genererCode();
            codes.invaliderActifs(telephone);
            // Le code est enregistré même sans compte : le plafond d'envois ne révèle rien.
            codes.inserer(new CodeOtp(UUID.randomUUID(), telephone, empreintes.empreinte(nouveau),
                    maintenant.plus(conf.dureeCode()), 0, false, maintenant));
            return comptes.eligible(telephone).isPresent() ? nouveau : null;
        });
        if (code == null) {
            LOG.info("Code demandé pour un numéro sans compte autorisé ({})", Telephones.masquer(telephone));
            return;
        }
        envoyeur.envoyer(telephone, code);
    }

    private String genererCode() {
        StringBuilder code = new StringBuilder(conf.longueurCode());
        for (int i = 0; i < conf.longueurCode(); i++) {
            code.append(ALEA.nextInt(10));
        }
        return code.toString();
    }
}
