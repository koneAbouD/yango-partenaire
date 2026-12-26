package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.DemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.JetonSuivi;
import ci.tmk.partenaire.application.domain.auth.ResultatConnexion;
import ci.tmk.partenaire.application.domain.auth.StatutDemandeConnexion;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.AlertesCompteService;
import ci.tmk.partenaire.application.services.OuvertureSessionMobileService;

/**
 * Le téléphone demandeur suit sa demande de connexion (ADR 0017) avec le jeton reçu à la création. Acceptée, elle
 * ouvre la session une seule fois et l'appareil devient connu ; refusée ou expirée, elle est refusée.
 */
public class SuivreDemandeConnexionUseCase {

    private final ValidationConnexionRepository validations;
    private final CompteMobileRepository comptes;
    private final OuvertureSessionMobileService ouverture;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;
    private final AlertesCompteService alertes;

    public SuivreDemandeConnexionUseCase(ValidationConnexionRepository validations, CompteMobileRepository comptes,
                                         OuvertureSessionMobileService ouverture, ExecuteurTransactionnel transaction,
                                         Clock horloge, AlertesCompteService alertes) {
        this.validations = validations;
        this.comptes = comptes;
        this.ouverture = ouverture;
        this.transaction = transaction;
        this.horloge = horloge;
        this.alertes = alertes;
    }

    private record Etat(DemandeConnexion demande, CompteMobile compte) {
    }

    public ResultatConnexion executer(UUID demandeId, String jetonSuivi) {
        Instant maintenant = horloge.instant();
        Etat etat = transaction.executer(() -> {
            DemandeConnexion d = validations.parIdVerrouille(demandeId)
                    .filter(x -> JetonSuivi.correspond(jetonSuivi, x.empreinteJeton()))
                    .orElseThrow(() -> new AuthentificationRefuseeException("DEMANDE_INCONNUE",
                            "Demande de connexion introuvable. Reconnectez-vous."));
            if (d.statut() == StatutDemandeConnexion.EN_ATTENTE && d.expiree(maintenant)) {
                validations.changerStatut(d.id(), StatutDemandeConnexion.EXPIREE, null, null);
                throw expiree();
            }
            switch (d.statut()) {
                case EN_ATTENTE -> {
                    return new Etat(d, null);
                }
                case REFUSEE -> throw new AuthentificationRefuseeException("CONNEXION_REFUSEE",
                        d.codeOublie()
                                ? "Votre demande de nouveau code a été refusée. Contactez votre administrateur."
                                : "Votre connexion sur ce téléphone a été refusée. Contactez votre prospecteur ou votre gestionnaire.");
                case EXPIREE -> throw expiree();
                case UTILISEE -> throw new AuthentificationRefuseeException("DEMANDE_UTILISEE",
                        "Cette demande a déjà servi. Reconnectez-vous.");
                case ACCEPTEE -> {
                    // Acceptée : la session ne s'ouvre qu'une fois, et ce téléphone devient connu.
                    CompteMobile compte = comptes.eligible(d.telephone()).orElseThrow(
                            () -> new AuthentificationRefuseeException("COMPTE_INACTIF",
                                    "Aucun compte actif n'est associé à ce numéro."));
                    validations.changerStatut(d.id(), StatutDemandeConnexion.UTILISEE, null, null);
                    validations.enregistrerAppareil(d.telephone(), d.appareilId(), maintenant, d.decidePar());
                    return new Etat(d, compte);
                }
                default -> throw new IllegalStateException("Statut inattendu " + d.statut());
            }
        });
        if (etat.compte() == null) {
            DemandeConnexion d = etat.demande();
            return new ResultatConnexion.EnAttente(d.id(), null, d.valideur(), d.expireLe(), d.motif());
        }
        DemandeConnexion d = etat.demande();
        ResultatConnexion.Ouverte ouverte = new ResultatConnexion.Ouverte(
                ouverture.ouvrirSurAppareil(etat.compte(), d.appareilId(), d.appareil()));
        transaction.executer(() -> alertes.nouvelleConnexion(d.telephone(), d.appareil(), "demande_connexion:" + d.id()));
        return ouverte;
    }

    private static AuthentificationRefuseeException expiree() {
        return new AuthentificationRefuseeException("DEMANDE_EXPIREE",
                "La demande n'a pas été validée à temps. Reconnectez-vous pour en envoyer une nouvelle.");
    }
}
