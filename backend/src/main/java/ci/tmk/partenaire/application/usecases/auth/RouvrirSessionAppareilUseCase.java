package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;
import java.time.Instant;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.JetonSuivi;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.auth.ParametresConnexion;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil.MotifRevocation;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.OuvertureSessionMobileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Déverrouillage par code (ADR 0029) : le téléphone présente le jeton de sa session d'appareil, sorti du coffre
 * chiffré, et reçoit des jetons Keycloak neufs avec un nouveau jeton d'appareil. La session ne dépend donc pas des
 * délais du realm, seulement de sa propre fenêtre glissante.
 * <p>
 * Rotation tolérante aux réponses perdues : le jeton courant reste valable tant que le jeton proposé n'a pas servi.
 * Un jeton retiré présenté de nouveau trahit une copie : la session est révoquée.
 */
public class RouvrirSessionAppareilUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(RouvrirSessionAppareilUseCase.class);
    private static final String MESSAGE = "Votre session sur ce téléphone a pris fin. Reconnectez-vous.";

    private final SessionAppareilRepository sessions;
    private final CompteMobileRepository comptes;
    private final ValidationConnexionRepository validations;
    private final OuvertureSessionMobileService ouverture;
    private final ExecuteurTransactionnel transaction;
    private final ParametresConnexion conf;
    private final Clock horloge;

    public RouvrirSessionAppareilUseCase(SessionAppareilRepository sessions, CompteMobileRepository comptes,
                                         ValidationConnexionRepository validations,
                                         OuvertureSessionMobileService ouverture,
                                         ExecuteurTransactionnel transaction, ParametresConnexion conf,
                                         Clock horloge) {
        this.sessions = sessions;
        this.comptes = comptes;
        this.validations = validations;
        this.ouverture = ouverture;
        this.transaction = transaction;
        this.conf = conf;
        this.horloge = horloge;
    }

    /** Issue de la vérification : une révocation doit être validée avant le refus, d'où ce résultat. */
    private record Verification(CompteMobile compte, String nouveauJeton, String refus) {
    }

    public Jetons executer(String jeton, String appareilId) {
        if (jeton == null || jeton.isBlank()) {
            throw refus("SESSION_APPAREIL_INCONNUE");
        }
        Instant maintenant = horloge.instant();
        Verification v = transaction.executer(() -> verifier(jeton, appareilId, maintenant));
        if (v.refus() != null) {
            throw refus(v.refus());
        }
        // Keycloak hors transaction. Un échec ici laisse le jeton courant valable : le téléphone réessaiera.
        return ouverture.ouvrir(v.compte()).avecJetonAppareil(v.nouveauJeton());
    }

    private Verification verifier(String jeton, String appareilId, Instant maintenant) {
        SessionAppareil.Presentation p = sessions.parEmpreinteVerrouillee(JetonSuivi.empreinte(jeton)).orElse(null);
        if (p == null) {
            return new Verification(null, null, "SESSION_APPAREIL_INCONNUE");
        }
        SessionAppareil s = p.session();
        String telephone = Telephones.masquer(s.telephone());
        if (s.motifRevocation() == MotifRevocation.NUMERO_CHANGE) {
            return new Verification(null, null, "NUMERO_CHANGE");
        }
        if (s.motifRevocation() == MotifRevocation.NOUVELLE_CONNEXION && s.appareilId().equals(appareilId)
                && !validations.appareilConnu(s.telephone(), appareilId)) {
            return new Verification(null, null, "TELEPHONE_REMPLACE");
        }
        if (s.revoqueeLe() != null) {
            return new Verification(null, null, "SESSION_APPAREIL_FERMEE");
        }
        if (p.jeton() == SessionAppareil.Jeton.RETIRE) {
            LOG.warn("Jeton d'appareil déjà remplacé présenté pour {} : session révoquée", telephone);
            return fermer(s, maintenant, MotifRevocation.REUTILISATION);
        }
        if (!s.appareilId().equals(appareilId)) {
            LOG.warn("Jeton d'appareil de {} présenté par un autre téléphone : session révoquée", telephone);
            return fermer(s, maintenant, MotifRevocation.AUTRE_APPAREIL);
        }
        if (!s.active(maintenant)) {
            return fermer(s, maintenant, MotifRevocation.EXPIREE);
        }
        CompteMobile compte = comptes.eligible(s.telephone()).orElse(null);
        if (compte == null) {
            LOG.info("Session d'appareil de {} fermée : plus de compte actif", telephone);
            return fermer(s, maintenant, MotifRevocation.COMPTE_INACTIF);
        }
        String nouveau = JetonSuivi.nouveau();
        sessions.renouveler(s.id(), p.jeton() == SessionAppareil.Jeton.PROPOSE, JetonSuivi.empreinte(nouveau),
                maintenant, maintenant.plus(conf.dureeSessionAppareil()));
        return new Verification(compte, nouveau, null);
    }

    private Verification fermer(SessionAppareil s, Instant maintenant, MotifRevocation motif) {
        sessions.revoquer(s.id(), maintenant, motif, null);
        return new Verification(null, null, "SESSION_APPAREIL_FERMEE");
    }

    private static AuthentificationRefuseeException refus(String code) {
        return switch (code) {
            case "NUMERO_CHANGE" -> AuthentificationRefuseeException.numeroChange();
            case "TELEPHONE_REMPLACE" -> AuthentificationRefuseeException.telephoneRemplace();
            default -> new AuthentificationRefuseeException(code, MESSAGE);
        };
    }
}
