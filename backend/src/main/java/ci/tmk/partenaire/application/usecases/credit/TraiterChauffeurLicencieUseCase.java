package ci.tmk.partenaire.application.usecases.credit;

import java.util.Map;

import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.credit.AvanceOuverte;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.services.NotificationService;
import org.springframework.transaction.annotation.Transactional;

/** Scénario 7 : un chauffeur retiré du parc avec une dette ouverte passe en contentieux. */
public class TraiterChauffeurLicencieUseCase {

    private final AvanceRepository avances;
    private final NotificationService notifications;

    public TraiterChauffeurLicencieUseCase(AvanceRepository avances, NotificationService notifications) {
        this.avances = avances;
        this.notifications = notifications;
    }

    @Transactional
    public void executer(ChauffeurLicencie evenement) {
        for (AvanceOuverte avance : avances.avancesOuvertesPourMiseAJour(evenement.chauffeurId())) {
            if (!avance.statut().peutPasserA(StatutAvance.CONTENTIEUX)) {
                continue;
            }
            avances.passerEnContentieux(avance.avanceId());
            notifications.alerter("CONTENTIEUX_AUTOMATIQUE", Map.of("chauffeur", avance.nomChauffeur(),
                    "motif", "chauffeur retiré du parc Yango"), avance.avanceId().toString(), Roles.ADMIN);
        }
    }
}
