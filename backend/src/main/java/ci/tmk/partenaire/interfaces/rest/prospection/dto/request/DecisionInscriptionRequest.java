package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DecisionInscriptionRequest(@NotNull Decision decision, @Size(max = 500) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String motif) {

    public enum Decision { VALIDER, REJETER }
}
