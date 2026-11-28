package ci.tmk.partenaire.interfaces.rest.common;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MotifRequest(
        @NotBlank @Size(max = 500) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String motif) {
}
