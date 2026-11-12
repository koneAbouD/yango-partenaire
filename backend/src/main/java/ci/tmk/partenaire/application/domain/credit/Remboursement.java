package ci.tmk.partenaire.application.domain.credit;

import java.time.Instant;
import java.util.UUID;

public record Remboursement(UUID id, UUID chauffeurId, long montant, CanalRemboursement canal, String reference,
                            String encaissePar, Instant date) {
}
