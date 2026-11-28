package ci.tmk.partenaire.application.domain.yango;

import java.util.List;

/** Page de {@code cars/list} ; {@code total} est le nombre de véhicules du parc. */
public record PageVehiculesParc(List<VehiculeParcYango> vehicules, int total) {
}
