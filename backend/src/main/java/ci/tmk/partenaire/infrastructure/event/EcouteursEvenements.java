package ci.tmk.partenaire.infrastructure.event;

import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.application.domain.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.application.domain.yango.AlerteYango;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.usecases.credit.TraiterChauffeurLicencieUseCase;
import ci.tmk.partenaire.application.usecases.credit.TraiterOperationYangoTermineeUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererOffreBienvenueUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererRecompensesUseCase;
import ci.tmk.partenaire.application.usecases.notification.RelayerAlerteSystemeUseCase;
import ci.tmk.partenaire.application.usecases.prospection.TraiterCreationProfilUseCase;
import ci.tmk.partenaire.application.usecases.prospection.TraiterCreationVehiculeUseCase;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Adaptateur entrant des événements métier : chaque événement est traité de façon asynchrone, après la
 * validation de la transaction qui l'a publié, dans une nouvelle transaction.
 */
@Component
class EcouteursEvenements {

    private final TraiterOperationYangoTermineeUseCase operationTerminee;
    private final TraiterChauffeurLicencieUseCase chauffeurLicencie;
    private final RelayerAlerteSystemeUseCase alertes;
    private final TraiterCreationProfilUseCase creationProfil;
    private final GererRecompensesUseCase recompenses;
    private final GererOffreBienvenueUseCase bienvenue;
    private final TraiterCreationVehiculeUseCase creationVehicule;

    EcouteursEvenements(TraiterOperationYangoTermineeUseCase operationTerminee,
                        TraiterChauffeurLicencieUseCase chauffeurLicencie, RelayerAlerteSystemeUseCase alertes,
                        TraiterCreationProfilUseCase creationProfil, GererRecompensesUseCase recompenses,
                        GererOffreBienvenueUseCase bienvenue, TraiterCreationVehiculeUseCase creationVehicule) {
        this.operationTerminee = operationTerminee;
        this.chauffeurLicencie = chauffeurLicencie;
        this.alertes = alertes;
        this.creationProfil = creationProfil;
        this.recompenses = recompenses;
        this.bienvenue = bienvenue;
        this.creationVehicule = creationVehicule;
    }

    @ApplicationModuleListener
    void surOperationYangoTerminee(OperationYangoTerminee evenement) {
        switch (evenement.type()) {
            case CREATION_PROFIL -> {
                creationProfil.executer(evenement);
                bienvenue.surProfilCree(evenement);
            }
            case BONUS, REFERAL -> recompenses.surOperationTerminee(evenement);
            case CHANGEMENT_REGLE -> bienvenue.surChangementRegle(evenement);
            case CREATION_VEHICULE -> creationVehicule.executer(evenement);
            case TOPUP, RETENUE -> operationTerminee.executer(evenement);
        }
    }

    @ApplicationModuleListener
    void surChauffeurLicencie(ChauffeurLicencie evenement) {
        chauffeurLicencie.executer(evenement);
    }

    @ApplicationModuleListener
    void surAlerteYango(AlerteYango alerte) {
        alertes.executer(alerte);
    }

    @ApplicationModuleListener
    void surEcartsSolde(EcartsSoldeDetectes ecarts) {
        alertes.executer(ecarts);
    }
}
