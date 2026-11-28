package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RafraichissementRequest(@NotBlank @Size(max = 8192) String jetonRafraichissement) {
}
