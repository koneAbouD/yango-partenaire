package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RemboursementResponse(UUID id, UUID chauffeurId, long montant, String canal, String reference,
                                    String encaissePar, Instant date) {
}
