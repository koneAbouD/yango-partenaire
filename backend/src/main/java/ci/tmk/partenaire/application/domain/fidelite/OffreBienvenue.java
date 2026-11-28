package ci.tmk.partenaire.application.domain.fidelite;

import java.time.Instant;
import java.util.UUID;

/** Règle de travail réduite des nouveaux chauffeurs, rétablie automatiquement à l'échéance (section 5.1). */
public record OffreBienvenue(UUID chauffeurId, String yangoDriverId, String niveau, String workRuleId,
                             Instant debut, Instant fin, String statut, UUID operationYangoId) {
}
