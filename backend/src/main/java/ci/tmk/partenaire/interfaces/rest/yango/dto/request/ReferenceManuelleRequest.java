package ci.tmk.partenaire.interfaces.rest.yango.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ReferenceManuelleRequest(@NotBlank String reference) {
}
