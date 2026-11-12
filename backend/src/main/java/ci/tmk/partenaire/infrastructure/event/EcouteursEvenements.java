package ci.tmk.partenaire.infrastructure.event;

import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.application.domain.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.application.domain.yango.AlerteYango;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.usecases.credit.TraiterChauffeurLicencieUseCase;
import ci.tmk.partenaire.application.usecases.credit.TraiterOperationYangoTermineeUseCase;
import ci.tmk.partenaire.application.usecases.notification.RelayerAlerteSystemeUseCase;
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

    EcouteursEvenements(TraiterOperationYangoTermineeUseCase operationTerminee,
                        TraiterChauffeurLicencieUseCase chauffeurLicencie, RelayerAlerteSystemeUseCase alertes) {
        this.operationTerminee = operationTerminee;
        this.chauffeurLicencie = chauffeurLicencie;
        this.alertes = alertes;
    }

    @ApplicationModuleListener
    void surOperationYangoTerminee(OperationYangoTerminee evenement) {
        operationTerminee.executer(evenement);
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
