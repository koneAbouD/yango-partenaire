package ci.tmk.partenaire.interfaces.rest.remboursement.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RemboursementEspecesRequest(@NotNull UUID chauffeurId, @NotNull @Positive Long montant,
                                          String reference) {
}
