package ci.tmk.partenaire.interfaces.rest.common;

import jakarta.validation.constraints.NotBlank;

public record MotifRequest(@NotBlank String motif) {
}
