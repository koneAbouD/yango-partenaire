package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ConnexionRequest(@NotBlank String identifiant, @NotBlank String motDePasse) {
}
