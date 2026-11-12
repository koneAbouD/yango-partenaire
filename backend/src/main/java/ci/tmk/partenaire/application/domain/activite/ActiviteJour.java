package ci.tmk.partenaire.application.domain.activite;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Une journée d'activité (date en heure d'Abidjan). */
public record ActiviteJour(UUID chauffeurId, LocalDate date, int coursesTerminees, int annulees,
                           BigDecimal heuresConnexion, long revenuBrut, long margePartenaire) {
}
