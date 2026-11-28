package ci.tmk.partenaire.application.usecases.notification;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.notification.NotificationEnvoyee;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.NotificationRepository;
import org.springframework.transaction.annotation.Transactional;

/** Alertes du back-office, notifications du chauffeur et appareils push. */
public class ConsulterNotificationsUseCase {

    private final NotificationRepository notifications;

    public ConsulterNotificationsUseCase(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<NotificationEnvoyee> alertesNonLues(Set<String> roles, int limite) {
        return roles.isEmpty() ? List.of() : notifications.alertesNonLues(roles, Math.min(limite, 500));
    }

    @Transactional
    public void marquerLue(UUID notificationId, String par) {
        if (!notifications.marquerLue(notificationId, par)) {
            throw new RessourceIntrouvableException("Notification", notificationId);
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationEnvoyee> duChauffeur(UUID chauffeurId, int limite) {
        return notifications.pushDuChauffeur(chauffeurId, limite);
    }

    @Transactional
    public void enregistrerAppareil(UUID chauffeurId, String jetonPush, String plateforme) {
        notifications.enregistrerAppareil(chauffeurId, jetonPush, plateforme);
    }

    /** Retire l'appareil à la déconnexion : il ne reçoit plus les notifications de ce compte. */
    public void supprimerAppareil(UUID chauffeurId, String jetonPush) {
        notifications.supprimerAppareil(chauffeurId, jetonPush);
    }
}
