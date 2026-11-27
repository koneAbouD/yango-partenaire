package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangementVehiculeRequest(@NotBlank @Size(max = 30) String immatriculation) {
}
