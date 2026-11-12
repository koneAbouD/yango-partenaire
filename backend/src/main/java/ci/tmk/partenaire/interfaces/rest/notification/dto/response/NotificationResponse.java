package ci.tmk.partenaire.interfaces.rest.notification.dto.response;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(UUID id, String destinataireType, String destinataireId, String canal,
                                   String gabarit, String titre, String contenu, String reference, String statut,
                                   Instant creeLe) {
}
