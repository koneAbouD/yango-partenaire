package ci.tmk.partenaire.application.domain.notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationEnvoyee(UUID id, Destinataire.Type destinataireType, String destinataireId, Canal canal,
                                  String gabarit, String titre, String contenu, String reference, String statut,
                                  Instant creeLe) {
}
