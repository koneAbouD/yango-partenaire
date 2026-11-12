package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ActiviteJourResponse(UUID chauffeurId, LocalDate date, int coursesTerminees, int annulees,
                                   BigDecimal heuresConnexion, long revenuBrut, long margePartenaire) {
}
