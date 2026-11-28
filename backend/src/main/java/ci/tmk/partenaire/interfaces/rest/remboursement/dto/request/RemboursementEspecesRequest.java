package ci.tmk.partenaire.interfaces.rest.remboursement.dto.request;

import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RemboursementEspecesRequest(@NotNull UUID chauffeurId, @NotNull @Positive @Max(10_000_000) Long montant,
                                          @Size(max = 60) @Pattern(regexp = Saisies.REFERENCE, message = "lettres, chiffres et . _ / : # -") String reference) {
}
