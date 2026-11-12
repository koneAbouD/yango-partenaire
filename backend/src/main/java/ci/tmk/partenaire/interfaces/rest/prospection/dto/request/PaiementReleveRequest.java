package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import jakarta.validation.constraints.NotNull;

public record PaiementReleveRequest(@NotNull CanalRemboursement canal, String reference) {
}
