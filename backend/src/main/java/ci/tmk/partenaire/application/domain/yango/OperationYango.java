package ci.tmk.partenaire.application.domain.yango;

import java.time.Instant;
import java.util.UUID;

public record OperationYango(
        UUID id,
        TypeOperationYango type,
        UUID chauffeurId,
        String yangoDriverId,
        Long montant,
        String idempotencyToken,
        String refInterne,
        String yangoId,
        Integer version,
        StatutOperationYango statut,
        int tentatives,
        int relances,
        int verifications,
        Instant prochaineActionLe,
        boolean alerteEmise,
        String derniereErreur,
        String referenceManuelle,
        String payload,
        Instant creeLe,
        String creePar) {
}
