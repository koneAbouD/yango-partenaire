package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ParrainRequest(@NotBlank @Pattern(regexp = Saisies.CODE, message = "lettres, chiffres, _ et -") String code) {
}
