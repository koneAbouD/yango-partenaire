package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param jetonAppareil jeton de la session d'appareil à fermer aussi (ADR 0029), facultatif */
public record DeconnexionRequest(@NotBlank @Size(max = 8192) String jetonRafraichissement,
                                 @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "jeton d'appareil invalide") String jetonAppareil) {
}
