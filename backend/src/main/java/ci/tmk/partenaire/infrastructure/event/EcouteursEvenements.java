package ci.tmk.partenaire.infrastructure.event;

import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.application.domain.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.application.domain.yango.AlerteYango;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.usecases.credit.TraiterChauffeurLicencieUseCase;
import ci.tmk.partenaire.application.usecases.credit.TraiterOperationYangoTermineeUseCase;
import ci.tmk.partenaire.application.usecases.notification.RelayerAlerteSystemeUseCase;
import ci.tmk.partenaire.application.usecases.prospection.TraiterCreationProfilUseCase;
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

    EcouteursEvenements(TraiterOperationYangoTermineeUseCase operationTerminee,
                        TraiterChauffeurLicencieUseCase chauffeurLicencie, RelayerAlerteSystemeUseCase alertes,
                        TraiterCreationProfilUseCase creationProfil) {
        this.operationTerminee = operationTerminee;
        this.chauffeurLicencie = chauffeurLicencie;
        this.alertes = alertes;
        this.creationProfil = creationProfil;
    }

    @ApplicationModuleListener
    void surOperationYangoTerminee(OperationYangoTerminee evenement) {
        if (evenement.type() == TypeOperationYango.CREATION_PROFIL) {
            creationProfil.executer(evenement);
        } else {
            operationTerminee.executer(evenement);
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
