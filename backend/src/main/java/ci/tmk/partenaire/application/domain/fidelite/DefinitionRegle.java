package ci.tmk.partenaire.application.domain.fidelite;

import java.util.List;
import java.util.UUID;

/** Partie JSON d'une règle de promotion, telle que saisie au back-office et validée par JSON Schema. */
public record DefinitionRegle(String type, RegleCampagne.Cible cible, RegleCampagne.Periode periode,
                              List<RegleCampagne.Condition> conditions, RegleCampagne.Recompense recompense,
                              Long budgetMax, Long plafondParChauffeur, boolean cumulable, int priorite) {

    public RegleCampagne regle(UUID id, String code, String libelle, long budgetConsomme, boolean actif) {
        return new RegleCampagne(id, code, libelle, type, cible, periode, conditions == null ? List.of() : conditions,
                recompense, budgetMax, budgetConsomme, plafondParChauffeur, cumulable, priorite, actif);
    }
}
