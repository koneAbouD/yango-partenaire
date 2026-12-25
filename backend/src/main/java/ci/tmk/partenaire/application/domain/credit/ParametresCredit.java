package ci.tmk.partenaire.application.domain.credit;

import java.time.Duration;

/**
 * Règles de gestion du crédit (section 4.2), surchargeables en configuration.
 *
 * @param seuilValidationAuto    montant maximal validé automatiquement (si le niveau l'autorise)
 * @param seuilDoubleValidation  au-delà, deux gestionnaires distincts doivent valider
 * @param joursRetardBlocage     une échéance en retard de plus de N jours bloque les nouvelles avances
 * @param joursInactiviteBlocage un chauffeur {@code not_working} depuis plus de N jours est bloqué
 */
public record ParametresCredit(long seuilValidationAuto, long seuilDoubleValidation, int joursRetardBlocage,
                               int joursInactiviteBlocage, Retenue retenue, Contentieux contentieux) {

    /**
     * @param active       {@code false} : aucun prélèvement, quelle que soit l'autorisation du chauffeur (ADR 0036)
     * @param plancher     solde laissé au chauffeur pour qu'il puisse continuer à travailler
     * @param minimum      en dessous, aucune retenue n'est tentée
     * @param heureDebut   première heure (Abidjan) où la retenue peut s'exécuter
     * @param heureFin     dernière heure (Abidjan) où la retenue peut s'exécuter
     * @param anticipation une échéance est « due » à partir de {@code date_echeance - anticipation}
     */
    public record Retenue(boolean active, long plancher, long minimum, int heureDebut, int heureFin,
                          Duration anticipation) {
    }

    public record Contentieux(int proposeApresJours, int automatiqueApresJours) {
    }
}
