package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DemandeCodeRequest(@NotBlank @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String telephone) {
}
