package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param jetonAppareil jeton de la session d'appareil, sorti du coffre chiffré par le code (ADR 0029)
 * @param appareilId    identifiant stable du téléphone (ADR 0017)
 */
public record ReouvertureAppareilRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "jeton d'appareil invalide") String jetonAppareil,
        @NotBlank @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "identifiant d'appareil invalide") String appareilId) {
}
