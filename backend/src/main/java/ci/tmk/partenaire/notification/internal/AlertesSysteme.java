package ci.tmk.partenaire.notification.internal;

import java.util.Map;

import ci.tmk.partenaire.commun.securite.Roles;
import ci.tmk.partenaire.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.notification.Notifications;
import ci.tmk.partenaire.yango.AlerteYango;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Relaye les alertes techniques (intégration Yango, contrôle comptable) vers le back-office. */
@Component
class AlertesSysteme {

    private final Notifications notifications;

    AlertesSysteme(Notifications notifications) {
        this.notifications = notifications;
    }

    @ApplicationModuleListener
    void surAlerteYango(AlerteYango alerte) {
        notifications.alerter("ALERTE_YANGO", Map.of("motif", alerte.code() + " — " + alerte.message()),
                alerte.operationId() == null ? null : alerte.operationId().toString(), Roles.ADMIN);
    }

    @ApplicationModuleListener
    void surEcartSolde(EcartsSoldeDetectes ecarts) {
        notifications.alerter("ECART_SOLDE",
                Map.of("motif", ecarts.ecarts().size() + " écart(s) entre solde_chauffeur et le journal"),
                null, Roles.ADMIN);
    }
}
