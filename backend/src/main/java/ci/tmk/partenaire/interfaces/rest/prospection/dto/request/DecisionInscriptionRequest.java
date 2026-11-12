package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import jakarta.validation.constraints.NotNull;

public record DecisionInscriptionRequest(@NotNull Decision decision, String motif) {

    public enum Decision { VALIDER, REJETER }
}
