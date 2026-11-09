package ci.tmk.partenaire.yango;

import java.util.List;

/** Page paginée par curseur ; {@code curseurSuivant == null} sur la dernière page. */
public record Page<T>(List<T> elements, String curseurSuivant) {
}
