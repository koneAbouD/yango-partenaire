package ci.tmk.partenaire.interfaces.rest.yango.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ReferenceManuelleRequest(@NotBlank @Size(max = 60) @Pattern(regexp = Saisies.REFERENCE, message = "lettres, chiffres et . _ / : # -") String reference) {
}
