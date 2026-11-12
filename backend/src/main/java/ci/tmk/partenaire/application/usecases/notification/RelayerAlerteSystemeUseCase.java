package ci.tmk.partenaire.application.usecases.notification;

import java.util.Map;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.application.domain.yango.AlerteYango;
import ci.tmk.partenaire.application.services.NotificationService;
import org.springframework.transaction.annotation.Transactional;

/** Relaye les alertes techniques (intégration Yango, contrôle comptable) vers le back-office. */
public class RelayerAlerteSystemeUseCase {

    private final NotificationService notifications;

    public RelayerAlerteSystemeUseCase(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public void executer(AlerteYango alerte) {
        notifications.alerter("ALERTE_YANGO", Map.of("motif", alerte.code() + " — " + alerte.message()),
                alerte.operationId() == null ? null : alerte.operationId().toString(), Roles.ADMIN);
    }

    @Transactional
    public void executer(EcartsSoldeDetectes ecarts) {
        notifications.alerter("ECART_SOLDE",
                Map.of("motif", ecarts.ecarts().size() + " écart(s) entre solde_chauffeur et le journal"),
                null, Roles.ADMIN);
    }
}
