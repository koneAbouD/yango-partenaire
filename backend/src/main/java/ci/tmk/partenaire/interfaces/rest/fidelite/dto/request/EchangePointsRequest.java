package ci.tmk.partenaire.interfaces.rest.fidelite.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record EchangePointsRequest(@Min(1) @Max(100) int lots) {
}
