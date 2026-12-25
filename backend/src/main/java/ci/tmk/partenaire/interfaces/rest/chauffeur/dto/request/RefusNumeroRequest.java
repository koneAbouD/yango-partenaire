package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Refus d'un changement de numéro (ADR 0037) ; le motif est montré au chauffeur. */
public record RefusNumeroRequest(
        @NotBlank @Size(max = 200) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String motif) {
}
