package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record NiveauRequest(@NotBlank String libelle, @Min(0) int seuilCourses, @Min(0) long plafondCredit,
                            @Min(1) @Max(720) int delaiHeures, @Min(1) @Max(6) int nombreVersements,
                            boolean validationAuto,
                            @NotNull @DecimalMin("0") @DecimalMax("10") BigDecimal multiplicateurPoints,
                            String workRuleId) {
}
