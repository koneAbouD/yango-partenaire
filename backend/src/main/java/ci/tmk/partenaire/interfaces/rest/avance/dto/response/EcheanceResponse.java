package ci.tmk.partenaire.interfaces.rest.avance.dto.response;

import java.time.Instant;
import java.util.UUID;

public record EcheanceResponse(UUID id, UUID avanceId, int rang, long montant, long montantRembourse,
                               Instant dateEcheance, String statut, Instant soldeeLe) {
}
