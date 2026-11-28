package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SuiviDemandeRequest(@NotBlank @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "jeton invalide") String jetonSuivi) {
}
