package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ParrainRequest(@NotBlank String code) {
}
