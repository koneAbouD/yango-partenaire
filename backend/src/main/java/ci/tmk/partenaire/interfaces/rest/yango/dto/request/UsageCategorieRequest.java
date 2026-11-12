package ci.tmk.partenaire.interfaces.rest.yango.dto.request;

import ci.tmk.partenaire.application.domain.yango.UsageCategorie;
import jakarta.validation.constraints.NotNull;

public record UsageCategorieRequest(@NotNull UsageCategorie usage) {
}
