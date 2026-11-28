package ci.tmk.partenaire.interfaces.rest.fidelite.dto.response;

import java.math.BigDecimal;

public record NiveauResponse(String code, int ordre, String libelle, int seuilCourses, long plafondCredit,
                             long delaiHeures, int nombreVersements, boolean validationAuto,
                             BigDecimal multiplicateurPoints, String workRuleId) {
}
