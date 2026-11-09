package ci.tmk.partenaire.credit;

import java.time.Instant;
import java.util.UUID;

public record DetteEnRetard(UUID avanceId, UUID chauffeurId, String nom, String telephone, StatutAvance statut,
                            long restant, Instant plusAncienneEcheance, long joursRetard,
                            boolean contentieuxPropose) {
}
