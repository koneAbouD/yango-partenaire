package ci.tmk.partenaire.application.domain.fidelite;

import java.math.BigDecimal;
import java.util.UUID;

/** Courses terminées d'un chauffeur sur une journée et multiplicateur de points de son niveau. */
public record CoursesDuJour(UUID chauffeurId, int courses, BigDecimal multiplicateur) {
}
