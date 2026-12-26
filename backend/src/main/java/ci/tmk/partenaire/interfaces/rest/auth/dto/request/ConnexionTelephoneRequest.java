package ci.tmk.partenaire.interfaces.rest.auth.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param appareilId identifiant stable du téléphone, tiré au sort par l'application à sa première ouverture
 * @param appareil   libellé lisible (« Android », « iPhone »), montré au valideur
 * @param codeOublie {@code true} si le code d'accès a été oublié ou bloqué : un administrateur valide (ADR 0041)
 */
public record ConnexionTelephoneRequest(@NotBlank @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String telephone,
                                        @NotBlank @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "identifiant d'appareil invalide") String appareilId,
                                        @Size(max = 100) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String appareil,
                                        Boolean codeOublie) {
}
