package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProspecteurRequest(@NotBlank @Size(max = 80) @Pattern(regexp = Saisies.LIBELLE, message = "lettres, chiffres et ponctuation courante") String nom,
                                 @NotBlank @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String telephone,
                                 @Pattern(regexp = "INDEPENDANT|SALARIE") String type, UUID superviseurId,
                                 Boolean creationDirecte) {
}
