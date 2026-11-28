package ci.tmk.partenaire.interfaces.rest.fidelite.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record RecompenseResponse(UUID id, UUID chauffeurId, UUID regleId, String type, String periode,
                                 LocalDate periodeDebut, LocalDate periodeFin, long montant, int points,
                                 String statut, String libelle, UUID filleulId, UUID operationYangoId,
                                 String validePar, String motif, Instant creeLe, Instant verseeLe) {
}
