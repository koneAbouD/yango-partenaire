package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PaiementReleveRequest(@NotNull CanalRemboursement canal, @Size(max = 60) @Pattern(regexp = Saisies.REFERENCE, message = "lettres, chiffres et . _ / : # -") String reference) {
}
