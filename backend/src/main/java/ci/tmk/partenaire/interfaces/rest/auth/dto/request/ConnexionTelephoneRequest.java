package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param appareilId identifiant stable du téléphone, tiré au sort par l'application à sa première ouverture
 * @param appareil   libellé lisible (« Android », « iPhone »), montré au valideur
 */
public record ConnexionTelephoneRequest(@NotBlank String telephone, @NotBlank @Size(max = 100) String appareilId,
                                        @Size(max = 100) String appareil) {
}
