package ci.tmk.partenaire.interfaces.rest.fidelite.dto.response;

import java.util.List;

public record FideliteResponse(String niveau, String niveauSuivant, Integer seuilNiveauSuivant, int coursesDuMois,
                               int points, int pointsParEchange, long valeurEchange,
                               List<PromotionEnCoursResponse> promotions, List<RecompenseResponse> recompenses,
                               String codeParrainage, int filleuls) {

    public record PromotionEnCoursResponse(String code, String libelle, String recurrence, String metrique,
                                           long progression, long objectif, long recompense, String typeGain) {
    }
}
