package ci.tmk.partenaire.interfaces.rest.avance.dto.request;

import jakarta.validation.constraints.NotNull;

public record DecisionValidationRequest(@NotNull Decision decision, String motif) {

    public enum Decision { VALIDER, REFUSER }
}
