package ci.tmk.partenaire.application.domain.fidelite;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;

/**
 * Période évaluée par une règle : la dernière période <b>terminée</b> de sa récurrence, si elle chevauche la
 * période de validité de la règle. Une règle ponctuelle est évaluée une fois, après sa date de fin.
 *
 * @param cle identifiant stable (ex. {@code 2026-11-11}, {@code 2026-W45}, {@code 2026-11}, {@code PONCTUELLE})
 */
public record PeriodeEvaluation(String cle, LocalDate debut, LocalDate fin) {

    public static Optional<PeriodeEvaluation> derniereTerminee(RegleCampagne.Periode p, LocalDate aujourdhui) {
        PeriodeEvaluation periode = switch (p.recurrence()) {
            case PONCTUELLE -> p.fin() == null || !p.fin().isBefore(aujourdhui) ? null
                    : new PeriodeEvaluation("PONCTUELLE", p.debut(), p.fin());
            case QUOTIDIENNE -> {
                LocalDate hier = aujourdhui.minusDays(1);
                yield new PeriodeEvaluation(hier.toString(), hier, hier);
            }
            case HEBDOMADAIRE -> {
                LocalDate lundi = aujourdhui.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
                yield new PeriodeEvaluation(lundi.get(IsoFields.WEEK_BASED_YEAR) + "-W"
                        + String.format("%02d", lundi.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)), lundi, lundi.plusDays(6));
            }
            case MENSUELLE -> {
                YearMonth mois = YearMonth.from(aujourdhui).minusMonths(1);
                yield new PeriodeEvaluation(mois.toString(), mois.atDay(1), mois.atEndOfMonth());
            }
        };
        if (periode == null || (p.debut() != null && periode.fin().isBefore(p.debut()))
                || (p.fin() != null && periode.debut().isAfter(p.fin()))) {
            return Optional.empty();
        }
        return Optional.of(periode);
    }

    /** Période en cours (pour afficher la progression du chauffeur), bornée par la validité de la règle. */
    public static PeriodeEvaluation enCours(RegleCampagne.Periode p, LocalDate aujourdhui) {
        return switch (p.recurrence()) {
            case PONCTUELLE -> new PeriodeEvaluation("PONCTUELLE", p.debut(), p.fin());
            case QUOTIDIENNE -> new PeriodeEvaluation(aujourdhui.toString(), aujourdhui, aujourdhui);
            case HEBDOMADAIRE -> {
                LocalDate lundi = aujourdhui.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new PeriodeEvaluation(lundi.toString(), lundi, lundi.plusDays(6));
            }
            case MENSUELLE -> {
                YearMonth mois = YearMonth.from(aujourdhui);
                yield new PeriodeEvaluation(mois.toString(), mois.atDay(1), mois.atEndOfMonth());
            }
        };
    }

    public boolean chevauche(LocalDate autreDebut, LocalDate autreFin) {
        return !debut.isAfter(autreFin) && !fin.isBefore(autreDebut);
    }
}
