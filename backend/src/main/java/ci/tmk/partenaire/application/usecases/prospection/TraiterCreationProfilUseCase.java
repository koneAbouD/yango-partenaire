package ci.tmk.partenaire.application.usecases.prospection;

import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.prospection.IdentiteDechiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.services.IdentiteService;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.OperationYangoService;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suite de la création du profil Yango (section 6.2, étapes 4 et 5) : en cas de succès, la fiche chauffeur est
 * créée et rattachée au prospecteur (le compteur d'activation démarre) ; si Yango signale un profil existant,
 * le dossier passe en {@code REJETEE_DOUBLON} (pas de prime) ; tout autre refus le met en {@code ECHEC_CREATION}.
 */
public class TraiterCreationProfilUseCase {

    /** Yango ne documente pas de code « doublon » : on reconnaît le message d'erreur (ADR 0011). */
    private static final Pattern DOUBLON = Pattern.compile("duplicat|already|exist|déjà|deja|conflict");

    private final InscriptionRepository inscriptions;
    private final ChauffeurRepository chauffeurs;
    private final IdentiteService identites;
    private final NotificationService notifications;
    private final Clock horloge;
    private final OperationYangoService operations;

    public TraiterCreationProfilUseCase(InscriptionRepository inscriptions, ChauffeurRepository chauffeurs,
                                        IdentiteService identites, NotificationService notifications, Clock horloge,
                                        OperationYangoService operations) {
        this.inscriptions = inscriptions;
        this.chauffeurs = chauffeurs;
        this.identites = identites;
        this.notifications = notifications;
        this.horloge = horloge;
        this.operations = operations;
    }

    @Transactional
    public void executer(OperationYangoTerminee evenement) {
        if (evenement.type() != TypeOperationYango.CREATION_PROFIL) {
            return;
        }
        InscriptionProspect inscription = inscriptions.findByOperationYangoPourMiseAJour(evenement.operationId())
                .orElse(null);
        if (inscription == null || (inscription.statut() != StatutInscription.CREATION_EN_COURS
                && inscription.statut() != StatutInscription.ECHEC_CREATION)) {
            return;
        }
        if (evenement.succes()) {
            inscription.statut().verifierTransition(StatutInscription.CREEE);
            IdentiteDechiffree identite = identites.devoiler(inscriptions.identite(inscription.id()).orElseThrow());
            var chauffeurId = chauffeurs.enregistrerDepuisInscription(evenement.reference(), inscription.prenom(),
                    inscription.nom(), identite.telephone(), identite.numeroPermis(), inscription.prospecteurId(),
                    horloge.instant());
            inscriptions.mettreAJour(inscription.id(), Map.of("statut", StatutInscription.CREEE.name(),
                    "chauffeur_id", chauffeurId, "profil_cree_le", horloge.instant(), "erreur_yango", ""));
            if (inscription.vehicule() != null) {
                // Le véhicule apporté suit le profil : créé dans le parc puis lié au chauffeur (ADR 0019).
                UUID operation = operations.planifierCreationVehicule(inscription.id(), chauffeurId,
                        evenement.reference(), Roles.SYSTEME);
                inscriptions.mettreAJour(inscription.id(), Map.of("vehicule_operation_id", operation));
            }
            return;
        }
        String motif = evenement.motifEchec() == null ? "Refus Yango" : evenement.motifEchec();
        StatutInscription cible = DOUBLON.matcher(motif.toLowerCase(Locale.ROOT)).find()
                ? StatutInscription.REJETEE_DOUBLON : StatutInscription.ECHEC_CREATION;
        if (cible != inscription.statut()) {
            inscription.statut().verifierTransition(cible);
        }
        inscriptions.mettreAJour(inscription.id(), Map.of("statut", cible.name(), "erreur_yango", motif));
        notifications.alerter("CREATION_PROFIL_ECHEC", Map.of("chauffeur", inscription.nomComplet(), "motif", motif),
                inscription.id().toString(), Roles.GESTIONNAIRE);
    }
}
