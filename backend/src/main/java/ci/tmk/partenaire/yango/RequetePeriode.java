package ci.tmk.partenaire.yango;

import java.time.Instant;

/** Fenêtre [debut, fin[ et curseur de pagination ({@code null} pour la première page). */
public record RequetePeriode(Instant debut, Instant fin, String curseur, int limite) {
}
