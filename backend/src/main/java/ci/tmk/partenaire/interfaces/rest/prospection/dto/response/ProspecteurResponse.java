package ci.tmk.partenaire.interfaces.rest.prospection.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ProspecteurResponse(UUID id, String nom, String telephone, UUID superviseurId, String statut,
                                  String type, Instant creeLe, boolean creationDirecte) {
}
