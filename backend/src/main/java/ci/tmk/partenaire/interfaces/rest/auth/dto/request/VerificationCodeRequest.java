package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerificationCodeRequest(@NotBlank @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String telephone,
                                      @NotBlank @Pattern(regexp = "^[0-9]{4,8}$", message = "code à chiffres") String code) {
}
