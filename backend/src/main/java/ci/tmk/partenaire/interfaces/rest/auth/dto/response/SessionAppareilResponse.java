package ci.tmk.partenaire.interfaces.rest.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Session d'un téléphone (ADR 0029), vue par la gestion.
 *
 * @param motifRevocation {@code null} tant que la session est ouverte
 */
public record SessionAppareilResponse(UUID id, String appareil, boolean active, Instant creeLe, Instant utiliseeLe,
                                      Instant expireLe, Instant revoqueeLe, String motifRevocation,
                                      String revoqueePar) {
}
