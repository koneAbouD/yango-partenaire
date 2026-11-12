package ci.tmk.partenaire.application.domain.fidelite;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * @param delai            délai de remboursement d'une avance
 * @param nombreVersements échéancier (ex. Or : remboursement en 2 fois)
 * @param validationAuto   validation automatique des recharges sous le seuil configuré
 */
public record ParametresNiveau(String code, int ordre, String libelle, int seuilCourses, long plafondCredit,
                               Duration delai, int nombreVersements, boolean validationAuto,
                               BigDecimal multiplicateurPoints, String workRuleId) {
}
