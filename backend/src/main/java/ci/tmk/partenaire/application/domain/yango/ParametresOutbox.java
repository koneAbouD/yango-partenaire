package ci.tmk.partenaire.application.domain.yango;

import java.time.Duration;
import java.util.List;

/**
 * @param delaisVerification    backoff du polling de statut (5 s, 15 s, 1 min, 5 min puis alerte)
 * @param delaisRenvoi          backoff des renvois après une erreur transitoire
 * @param alerteApresTentatives nombre de renvois en échec avant alerte
 */
public record ParametresOutbox(List<Duration> delaisVerification, List<Duration> delaisRenvoi,
                               int alerteApresTentatives, int tailleLot) {
}
