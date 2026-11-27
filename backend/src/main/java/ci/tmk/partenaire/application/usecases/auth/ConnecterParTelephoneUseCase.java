package ci.tmk.partenaire.application.usecases.auth;

import java.util.Optional;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.OuvertureSessionMobileService;
import ci.tmk.partenaire.application.usecases.chauffeur.SynchroniserChauffeursUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Première connexion d'un chauffeur ou d'un prospecteur sur un appareil, par son seul numéro de téléphone
 * (ADR 0015). Le numéro doit être celui d'un chauffeur actif du parc ou d'un prospecteur actif. Absent de la
 * base, il est cherché chez Yango ({@code driver-profiles/list}, recherche texte) et le chauffeur importé. Les
 * jetons émis servent aussitôt à choisir le code d'accès de l'appareil, qui protège les connexions suivantes.
 */
public class ConnecterParTelephoneUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ConnecterParTelephoneUseCase.class);

    private final CompteMobileRepository comptes;
    private final SynchroniserChauffeursUseCase synchronisation;
    private final OuvertureSessionMobileService ouverture;
    private final ExecuteurTransactionnel transaction;

    public ConnecterParTelephoneUseCase(CompteMobileRepository comptes, SynchroniserChauffeursUseCase synchronisation,
                                        OuvertureSessionMobileService ouverture, ExecuteurTransactionnel transaction) {
        this.comptes = comptes;
        this.synchronisation = synchronisation;
        this.ouverture = ouverture;
        this.transaction = transaction;
    }

    public Jetons executer(String telephoneSaisi) {
        String telephone = Telephones.normaliserIvoirien(telephoneSaisi);
        if (telephone == null) {
            throw new ExceptionMetier("TELEPHONE_INVALIDE", "Numéro attendu : 10 chiffres, par exemple 07 00 00 00 00");
        }
        CompteMobile compte = eligible(telephone).or(() -> importer(telephone))
                .orElseThrow(() -> new AuthentificationRefuseeException("COMPTE_INCONNU",
                        "Aucun chauffeur ni prospecteur actif n'est associé à ce numéro."));
        return ouverture.ouvrir(compte);
    }

    /** Chauffeur actif et/ou prospecteur actif : les rôles du compte suivent ce qui est trouvé. */
    private Optional<CompteMobile> eligible(String telephone) {
        return transaction.executer(() -> comptes.eligible(telephone));
    }

    /** Appel Yango hors transaction ; l'import lui-même se fait dans ses propres transactions. */
    private Optional<CompteMobile> importer(String telephone) {
        try {
            return synchronisation.importerParTelephone(telephone) ? eligible(telephone) : Optional.empty();
        } catch (YangoApiException e) {
            LOG.warn("Vérification du numéro {} chez Yango impossible : {}", Telephones.masquer(telephone),
                    e.getMessage());
            throw new ServiceAuthentificationIndisponibleException(
                    "Vérification du numéro impossible pour le moment. Réessayez dans quelques minutes.", e);
        }
    }
}
