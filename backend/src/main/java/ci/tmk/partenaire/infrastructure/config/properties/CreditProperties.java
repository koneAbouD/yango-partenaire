package ci.tmk.partenaire.infrastructure.config.properties;

import java.time.Duration;

import ci.tmk.partenaire.application.domain.credit.ParametresCredit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Règles de gestion du crédit (section 4.2). Aucune valeur métier en dur : tout est surchargeable.
 *
 * @param seuilValidationAuto     montant maximal validé automatiquement (si le niveau l'autorise)
 * @param seuilDoubleValidation   au-delà, deux gestionnaires distincts doivent valider
 * @param joursRetardBlocage      une échéance en retard de plus de N jours bloque les nouvelles avances
 * @param joursInactiviteBlocage  un chauffeur {@code not_working} depuis plus de N jours est bloqué
 */
@ConfigurationProperties(prefix = "credit")
public record CreditProperties(
        @DefaultValue("10000") long seuilValidationAuto,
        @DefaultValue("30000") long seuilDoubleValidation,
        @DefaultValue("3") int joursRetardBlocage,
        @DefaultValue("7") int joursInactiviteBlocage,
        @DefaultValue Retenue retenue,
        @DefaultValue Contentieux contentieux) {

    public ParametresCredit versDomaine() {
        return new ParametresCredit(seuilValidationAuto, seuilDoubleValidation, joursRetardBlocage,
                joursInactiviteBlocage,
                new ParametresCredit.Retenue(retenue.active(), retenue.plancher(), retenue.minimum(),
                        retenue.heureDebut(), retenue.heureFin(), retenue.anticipation()),
                new ParametresCredit.Contentieux(contentieux.proposeApresJours(), contentieux.automatiqueApresJours()));
    }

    /**
     * @param active        {@code false} (défaut) : aucun prélèvement sur le solde Yango (ADR 0036)
     * @param plancher      solde laissé au chauffeur pour qu'il puisse continuer à travailler
     * @param minimum       en dessous, aucune retenue n'est tentée
     * @param heureDebut    première heure (Abidjan) où la retenue peut s'exécuter
     * @param heureFin      dernière heure (Abidjan) où la retenue peut s'exécuter
     * @param anticipation  une échéance est « due » à partir de {@code date_echeance - anticipation}
     */
    public record Retenue(
            @DefaultValue("false") boolean active,
            @DefaultValue("1000") long plancher,
            @DefaultValue("500") long minimum,
            @DefaultValue("6") int heureDebut,
            @DefaultValue("23") int heureFin,
            @DefaultValue("0s") Duration anticipation) {
    }

    public record Contentieux(
            @DefaultValue("15") int proposeApresJours,
            @DefaultValue("30") int automatiqueApresJours) {
    }
}
