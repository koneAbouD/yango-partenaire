package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import java.math.BigDecimal;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record NiveauRequest(@NotBlank @Size(max = 40) @Pattern(regexp = Saisies.LIBELLE, message = "lettres, chiffres et ponctuation courante") String libelle, @Min(0) int seuilCourses, @Min(0) long plafondCredit,
                            @Min(1) @Max(720) int delaiHeures, @Min(1) @Max(6) int nombreVersements,
                            boolean validationAuto,
                            @NotNull @DecimalMin("0") @DecimalMax("10") BigDecimal multiplicateurPoints,
                            @Size(max = 64) @Pattern(regexp = Saisies.IDENTIFIANT, message = "identifiant de règle Yango") String workRuleId) {
}
