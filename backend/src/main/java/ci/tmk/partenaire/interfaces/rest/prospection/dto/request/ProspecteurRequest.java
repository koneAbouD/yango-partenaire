package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ProspecteurRequest(@NotBlank String nom, @NotBlank String telephone,
                                 @Pattern(regexp = "INDEPENDANT|SALARIE") String type, UUID superviseurId) {
}
