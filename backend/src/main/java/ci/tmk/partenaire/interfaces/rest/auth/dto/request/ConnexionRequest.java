package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ConnexionRequest(@NotBlank @Size(max = 120) @Pattern(regexp = "^[A-Za-z0-9._@+-]+$", message = "identifiant ou courriel attendu") String identifiant,
                                @NotBlank @Size(max = 128) String motDePasse) {
}
