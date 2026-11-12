package ci.tmk.partenaire.application.domain.credit;

import java.time.Duration;
import java.time.Instant;

/** Paliers de relance (section 4.4). */
public enum PalierRelance {
    J_MOINS_1, J, J_PLUS_3, J_PLUS_15, J_PLUS_30;

    /** Palier le plus élevé atteint ; {@code null} si plus de 24 h avant l'échéance. */
    public static PalierRelance atteint(Instant echeance, Instant maintenant, ParametresCredit.Contentieux conf) {
        Duration ecart = Duration.between(echeance, maintenant);
        if (ecart.compareTo(Duration.ofDays(conf.automatiqueApresJours())) >= 0) {
            return J_PLUS_30;
        }
        if (ecart.compareTo(Duration.ofDays(conf.proposeApresJours())) >= 0) {
            return J_PLUS_15;
        }
        if (ecart.compareTo(Duration.ofDays(3)) >= 0) {
            return J_PLUS_3;
        }
        if (!ecart.isNegative()) {
            return J;
        }
        if (ecart.compareTo(Duration.ofHours(-24)) >= 0) {
            return J_MOINS_1;
        }
        return null;
    }
}
