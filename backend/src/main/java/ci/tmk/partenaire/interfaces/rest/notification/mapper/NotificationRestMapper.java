package ci.tmk.partenaire.interfaces.rest.notification.mapper;

import java.util.List;

import ci.tmk.partenaire.application.domain.notification.NotificationEnvoyee;
import ci.tmk.partenaire.interfaces.rest.notification.dto.response.NotificationResponse;

public final class NotificationRestMapper {

    private NotificationRestMapper() {
    }

    public static List<NotificationResponse> versReponses(List<NotificationEnvoyee> notifications) {
        return notifications.stream().map(n -> new NotificationResponse(n.id(), n.destinataireType().name(),
                n.destinataireId(), n.canal().name(), n.gabarit(), n.titre(), n.contenu(), n.reference(), n.statut(),
                n.creeLe())).toList();
    }
}
