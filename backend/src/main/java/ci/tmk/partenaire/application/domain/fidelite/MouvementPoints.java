package ci.tmk.partenaire.application.domain.fidelite;

import java.time.Instant;

public record MouvementPoints(int points, String motif, Instant creeLe) {
}
