package ci.tmk.partenaire.application.domain.fidelite;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne.Periode;
import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne.Recurrence;
import org.junit.jupiter.api.Test;

class PeriodeEvaluationTest {

    private static final LocalDate MERCREDI = LocalDate.of(2026, 11, 11);

    @Test
    void derniereperiodeTermineeSelonLaRecurrence() {
        LocalDate debut = LocalDate.of(2026, 1, 1);
        assertThat(PeriodeEvaluation.derniereTerminee(new Periode(debut, null, Recurrence.QUOTIDIENNE), MERCREDI))
                .contains(new PeriodeEvaluation("2026-11-10", LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 10)));
        assertThat(PeriodeEvaluation.derniereTerminee(new Periode(debut, null, Recurrence.HEBDOMADAIRE), MERCREDI))
                .contains(new PeriodeEvaluation("2026-W45", LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8)));
        assertThat(PeriodeEvaluation.derniereTerminee(new Periode(debut, null, Recurrence.MENSUELLE), MERCREDI))
                .contains(new PeriodeEvaluation("2026-10", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
    }

    @Test
    void ponctuelleEvalueeApresSaFinSeulement() {
        Periode p = new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10), Recurrence.PONCTUELLE);
        assertThat(PeriodeEvaluation.derniereTerminee(p, LocalDate.of(2026, 11, 10))).isEmpty();
        assertThat(PeriodeEvaluation.derniereTerminee(p, MERCREDI)).isPresent();
    }

    @Test
    void horsValiditeDeLaRegle() {
        Periode future = new Periode(LocalDate.of(2026, 12, 1), null, Recurrence.QUOTIDIENNE);
        assertThat(PeriodeEvaluation.derniereTerminee(future, MERCREDI)).isEmpty();
        Periode echue = new Periode(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 9, 30), Recurrence.MENSUELLE);
        assertThat(PeriodeEvaluation.derniereTerminee(echue, MERCREDI)).isEmpty();
    }

    @Test
    void periodeEnCours() {
        assertThat(PeriodeEvaluation.enCours(new Periode(LocalDate.of(2026, 1, 1), null, Recurrence.HEBDOMADAIRE),
                MERCREDI).debut()).isEqualTo(LocalDate.of(2026, 11, 9));
        assertThat(PeriodeEvaluation.enCours(new Periode(LocalDate.of(2026, 1, 1), null, Recurrence.MENSUELLE),
                MERCREDI).fin()).isEqualTo(LocalDate.of(2026, 11, 30));
    }
}
