package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangementVehiculeRequest(@NotBlank @Size(max = 30) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String immatriculation) {
}
