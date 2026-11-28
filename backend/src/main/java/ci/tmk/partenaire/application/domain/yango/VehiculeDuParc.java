package ci.tmk.partenaire.application.domain.yango;

import java.time.Instant;
import java.util.List;

/** Véhicule de la copie locale du parc, avec les chauffeurs qui y sont liés (ADR 0021, 0023). */
public record VehiculeDuParc(VehiculeParcYango vehicule, List<String> conducteurs, Instant majLe) {
}
