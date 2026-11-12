package ci.tmk.partenaire.interfaces.rest.yango.dto.response;

import java.time.Instant;
import java.util.UUID;

public record OperationYangoResponse(UUID id, String type, UUID chauffeurId, String yangoDriverId, Long montant,
                                     String idempotencyToken, String refInterne, String yangoId, Integer version,
                                     String statut, int tentatives, int relances, int verifications,
                                     Instant prochaineActionLe, boolean alerteEmise, String derniereErreur,
                                     String referenceManuelle, Instant creeLe, String creePar) {
}
