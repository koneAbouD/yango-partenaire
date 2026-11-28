package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReinitialisationRequest(@NotBlank @Email(message = "courriel attendu") @Size(max = 120) String email) {
}
