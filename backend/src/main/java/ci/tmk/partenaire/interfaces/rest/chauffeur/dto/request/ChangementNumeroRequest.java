package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Changement de numéro demandé par le chauffeur (ADR 0037).
 *
 * @param jetonAppareil jeton de la session d'appareil, sorti du coffre chiffré par le code d'accès (ADR 0029)
 * @param appareilId    identifiant stable du téléphone (ADR 0017)
 */
public record ChangementNumeroRequest(
        @NotBlank @Size(max = 20) @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String nouveauTelephone,
        @NotBlank @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "jeton d'appareil invalide") String jetonAppareil,
        @NotBlank @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "identifiant d'appareil invalide") String appareilId) {
}
