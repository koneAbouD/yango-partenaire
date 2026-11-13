package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

public record DemandeCodeRequest(@NotBlank String telephone) {
}
