package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.AncienNumero;
import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Vérifications faites au téléphone par la gestion (ADR 0037).
 *
 * @param ancienNumero     le chauffeur a confirmé à l'ancien numéro, ou celui-ci est injoignable
 * @param identiteVerifiee permis et date de naissance contrôlés ; exigé, avec un motif, si l'ancien est injoignable
 * @param numeroDicte      nouveau numéro dicté par le chauffeur, qui a rappelé depuis ce numéro
 */
public record AcceptationNumeroRequest(
        @NotNull AncienNumero ancienNumero,
        boolean identiteVerifiee,
        @Size(max = 500) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String motif,
        @NotBlank @Size(max = 20) @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String numeroDicte) {
}
