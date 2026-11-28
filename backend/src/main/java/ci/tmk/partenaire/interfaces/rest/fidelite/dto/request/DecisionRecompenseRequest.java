package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DecisionRecompenseRequest(boolean accepter, @Size(max = 500) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String motif) {
}
