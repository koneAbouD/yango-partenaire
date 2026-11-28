package ci.tmk.partenaire.application.domain.fidelite;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Règle de promotion configurable sans développement (section 5.3), stockée en JSON.
 *
 * @param type       BONUS_OBJECTIF, POINTS, CASHBACK, PONCTUELLE… (libellé libre pour le suivi)
 * @param budgetMax  {@code null} = sans budget ; {@code budgetConsomme} ne le dépasse jamais (scénario 8)
 * @param plafondParChauffeur montant maximal d'une récompense de cette règle pour un chauffeur ({@code null} = aucun)
 */
public record RegleCampagne(UUID id, String code, String libelle, String type, Cible cible, Periode periode,
                            List<Condition> conditions, Recompense recompense, Long budgetMax, long budgetConsomme,
                            Long plafondParChauffeur, boolean cumulable, int priorite, boolean actif) {

    public DefinitionRegle definition() {
        return new DefinitionRegle(type, cible, periode, conditions, recompense, budgetMax, plafondParChauffeur,
                cumulable, priorite);
    }

    /**
     * @param tous        tous les chauffeurs actifs
     * @param niveaux     restreint à ces niveaux
     * @param chauffeurs  liste explicite d'identifiants
     * @param nouveauxJours chauffeurs inscrits depuis moins de N jours
     */
    public record Cible(boolean tous, List<String> niveaux, List<UUID> chauffeurs, Integer nouveauxJours) {

        public boolean concerne(MetriquesChauffeur m) {
            boolean liste = (niveaux == null || niveaux.isEmpty() || niveaux.contains(m.niveau()))
                    && (chauffeurs == null || chauffeurs.isEmpty() || chauffeurs.contains(m.chauffeurId()))
                    && (nouveauxJours == null || m.ancienneteJours() <= nouveauxJours);
            return tous ? liste : liste && (niveaux != null && !niveaux.isEmpty()
                    || chauffeurs != null && !chauffeurs.isEmpty() || nouveauxJours != null);
        }
    }

    /** @param recurrence PONCTUELLE, QUOTIDIENNE, HEBDOMADAIRE ou MENSUELLE */
    public record Periode(LocalDate debut, LocalDate fin, Recurrence recurrence) {
    }

    public enum Recurrence { PONCTUELLE, QUOTIDIENNE, HEBDOMADAIRE, MENSUELLE }

    /**
     * @param operateur {@code >=}, {@code <=}, {@code =} ou {@code entre} (avec {@code valeurMax})
     */
    public record Condition(Metrique metrique, String operateur, BigDecimal valeur, BigDecimal valeurMax) {

        public boolean verifiee(MetriquesChauffeur m) {
            BigDecimal mesure = m.valeur(metrique);
            return switch (operateur) {
                case ">=" -> mesure.compareTo(valeur) >= 0;
                case "<=" -> mesure.compareTo(valeur) <= 0;
                case "=" -> mesure.compareTo(valeur) == 0;
                case "entre" -> mesure.compareTo(valeur) >= 0 && valeurMax != null && mesure.compareTo(valeurMax) <= 0;
                default -> false;
            };
        }
    }

    /**
     * @param type   MONTANT (FCFA), POURCENTAGE (de la métrique {@code base}), POINTS
     * @param base   métrique sur laquelle s'applique un pourcentage (ex. MONTANT_REMBOURSE)
     */
    public record Recompense(TypeGain type, BigDecimal valeur, Metrique base) {
    }

    public enum TypeGain { MONTANT, POURCENTAGE, POINTS }
}
