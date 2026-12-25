package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Changement de numéro créé par la gestion pour un chauffeur sans accès à l'application (ADR 0037). */
public record ChangementNumeroGestionRequest(
        @NotBlank @Size(max = 20) @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String nouveauTelephone) {
}
