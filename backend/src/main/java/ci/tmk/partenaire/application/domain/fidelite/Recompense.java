package ci.tmk.partenaire.application.domain.fidelite;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Récompense attribuée à un chauffeur ; un montant est versé sur son solde Yango, des points sur son compte. */
public record Recompense(UUID id, UUID chauffeurId, UUID regleId, TypeRecompense type, String periode,
                         LocalDate periodeDebut, LocalDate periodeFin, long montant, int points, boolean cumulable,
                         StatutRecompense statut, UUID filleulId, String detail, UUID operationYangoId,
                         String validePar, String motif, Instant creeLe, Instant verseeLe) {
}
