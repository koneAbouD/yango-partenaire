package ci.tmk.partenaire.application.domain.fidelite;

import java.math.BigDecimal;

/**
 * Paramètres des modèles de fidélité (section 5.1), exemples à calibrer.
 *
 * @param seuilVersementAuto       une récompense inférieure ou égale est versée sans validation
 * @param workRuleStandard         règle de travail rétablie à la fin de l'offre de bienvenue (vide = aucune action)
 */
public record ParametresFidelite(int pointsParCourse, int pointsRemboursementALHeure, int pointsParEchange,
                                 long valeurEchange, BigDecimal tauxCashback, long plafondCashbackMensuel,
                                 int coursesParrainage, int joursParrainage, long primeParrainage,
                                 int joursBienvenue, long seuilVersementAuto, String workRuleStandard) {
}
