package ci.tmk.partenaire.application.domain.fidelite;

import java.util.List;

/** Vue « fidélité » du chauffeur : niveau, progression, points, promotions en cours, parrainage. */
public record FideliteChauffeur(String niveau, String niveauSuivant, Integer seuilNiveauSuivant, int coursesDuMois,
                                int points, int pointsParEchange, long valeurEchange,
                                List<PromotionEnCours> promotions, List<Recompense> recompenses,
                                String codeParrainage, int filleuls) {

    /** Promotion applicable avec la progression du chauffeur sur sa période en cours. */
    public record PromotionEnCours(String code, String libelle, String recurrence, String metrique, long progression,
                                   long objectif, long recompense, String typeGain) {
    }
}
