package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** @param definition règle au format du schéma {@code regle-promotion} (cible, période, conditions, récompense…) */
public record PromotionRequest(String code, @NotBlank String libelle, @NotNull JsonNode definition) {
}
