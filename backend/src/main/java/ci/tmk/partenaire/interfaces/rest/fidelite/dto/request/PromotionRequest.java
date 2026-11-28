package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param definition règle au format du schéma {@code regle-promotion} (cible, période, conditions, récompense…) */
public record PromotionRequest(@Pattern(regexp = Saisies.CODE, message = "lettres, chiffres, _ et -") String code,
                               @NotBlank @Size(max = 80) @Pattern(regexp = Saisies.LIBELLE, message = "lettres, chiffres et ponctuation courante") String libelle, @NotNull JsonNode definition) {
}
