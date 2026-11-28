package ci.tmk.partenaire.application.usecases.prospection;

import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.services.NotificationService;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suite de la création du véhicule d'un dossier (ADR 0019) : créé et lié, il devient le véhicule du chauffeur ;
 * refusé, le dossier garde le motif et la gestion est alertée. Le profil du chauffeur reste créé dans les deux cas.
 */
public class TraiterCreationVehiculeUseCase {

    private final InscriptionRepository inscriptions;
    private final ChauffeurRepository chauffeurs;
    private final NotificationService notifications;

    public TraiterCreationVehiculeUseCase(InscriptionRepository inscriptions, ChauffeurRepository chauffeurs,
                                          NotificationService notifications) {
        this.inscriptions = inscriptions;
        this.chauffeurs = chauffeurs;
        this.notifications = notifications;
    }

    @Transactional
    public void executer(OperationYangoTerminee evenement) {
        if (evenement.type() != TypeOperationYango.CREATION_VEHICULE) {
            return;
        }
        InscriptionProspect inscription = inscriptions
                .findByIdPourMiseAJour(UUID.fromString(evenement.refInterne())).orElse(null);
        if (inscription == null || inscription.vehicule() == null) {
            return;
        }
        VehiculeACreer v = inscription.vehicule();
        if (evenement.succes()) {
            chauffeurs.enregistrerVehicule(inscription.chauffeurId(), new ProfilChauffeurYango.VehiculeYango(
                    evenement.reference(), v.immatriculation(), v.marque(), v.modele()));
            inscriptions.mettreAJour(inscription.id(), Map.of("vehicule_yango_car_id", evenement.reference(),
                    "vehicule_erreur", ""));
            return;
        }
        String motif = evenement.motifEchec() == null ? "Refus Yango" : evenement.motifEchec();
        inscriptions.mettreAJour(inscription.id(), Map.of("vehicule_erreur", motif));
        notifications.alerter("VEHICULE_INSCRIPTION_ECHEC", Map.of("immatriculation", v.immatriculation(),
                "chauffeur", inscription.nomComplet(), "motif", motif), inscription.id().toString(), Roles.GESTIONNAIRE);
    }
}
