package ci.tmk.partenaire.application.domain.fidelite;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class MoteurReglesTest {

    private static final UUID CHAUFFEUR = UUID.randomUUID();

    private static MetriquesChauffeur mesures(String niveau, int courses, long rembourse, int anciennete) {
        return new MetriquesChauffeur(CHAUFFEUR, "drv-1", niveau, courses, new BigDecimal("40"), rembourse, 0,
                anciennete, 0, BigDecimal.ZERO);
    }

    private static RegleCampagne regle(RegleCampagne.Cible cible, List<RegleCampagne.Condition> conditions,
                                       RegleCampagne.Recompense recompense, Long plafond) {
        return new RegleCampagne(UUID.randomUUID(), "SEMAINE", "Objectif semaine", "BONUS_OBJECTIF", cible,
                new RegleCampagne.Periode(LocalDate.of(2026, 11, 1), null, RegleCampagne.Recurrence.HEBDOMADAIRE),
                conditions, recompense, 100_000L, 0, plafond, true, 1, true);
    }

    private static RegleCampagne.Condition condition(Metrique m, String op, int valeur, Integer max) {
        return new RegleCampagne.Condition(m, op, BigDecimal.valueOf(valeur), max == null ? null : BigDecimal.valueOf(max));
    }

    private static final RegleCampagne.Cible TOUS = new RegleCampagne.Cible(true, null, null, null);

    @Test
    void montantFixeQuandToutesLesConditionsSontRemplies() {
        var r = regle(TOUS, List.of(condition(Metrique.COURSES_TERMINEES, ">=", 60, null),
                        condition(Metrique.HEURES_CONNEXION, ">=", 30, null)),
                new RegleCampagne.Recompense(RegleCampagne.TypeGain.MONTANT, BigDecimal.valueOf(3000), null), null);

        assertThat(MoteurRegles.evaluer(r, mesures("BRONZE", 60, 0, 100))).contains(new Gain(3000, 0));
        assertThat(MoteurRegles.evaluer(r, mesures("BRONZE", 59, 0, 100))).isEmpty();
    }

    @Test
    void pourcentagePlafonneParChauffeur() {
        var r = regle(TOUS, List.of(condition(Metrique.MONTANT_REMBOURSE, ">=", 1, null)),
                new RegleCampagne.Recompense(RegleCampagne.TypeGain.POURCENTAGE, BigDecimal.valueOf(2),
                        Metrique.MONTANT_REMBOURSE), 1000L);

        assertThat(MoteurRegles.evaluer(r, mesures("OR", 0, 30_000, 100))).contains(new Gain(600, 0));
        assertThat(MoteurRegles.evaluer(r, mesures("OR", 0, 80_000, 100))).contains(new Gain(1000, 0));
    }

    @Test
    void cibleParNiveauEtNouveauxChauffeurs() {
        var or = new RegleCampagne.Cible(false, List.of("OR", "PLATINE"), null, null);
        var nouveaux = new RegleCampagne.Cible(false, null, null, 30);
        var conditions = List.of(condition(Metrique.COURSES_TERMINEES, "entre", 10, 20));
        var points = new RegleCampagne.Recompense(RegleCampagne.TypeGain.POINTS, BigDecimal.valueOf(100), null);

        assertThat(MoteurRegles.evaluer(regle(or, conditions, points, null), mesures("OR", 15, 0, 400)))
                .contains(new Gain(0, 100));
        assertThat(MoteurRegles.evaluer(regle(or, conditions, points, null), mesures("ARGENT", 15, 0, 400))).isEmpty();
        assertThat(MoteurRegles.evaluer(regle(nouveaux, conditions, points, null), mesures("BRONZE", 15, 0, 12)))
                .isPresent();
        assertThat(MoteurRegles.evaluer(regle(nouveaux, conditions, points, null), mesures("BRONZE", 15, 0, 45)))
                .isEmpty();
        assertThat(MoteurRegles.evaluer(regle(or, conditions, points, null), mesures("OR", 21, 0, 400))).isEmpty();
    }

    @Test
    void regleInactiveOuCibleVideNeRapporteRien() {
        var conditions = List.of(condition(Metrique.RETARDS, "=", 0, null));
        var gain = new RegleCampagne.Recompense(RegleCampagne.TypeGain.MONTANT, BigDecimal.valueOf(500), null);
        var inactive = new RegleCampagne(UUID.randomUUID(), "X", "X", "AUTRE", TOUS,
                new RegleCampagne.Periode(LocalDate.of(2026, 1, 1), null, RegleCampagne.Recurrence.MENSUELLE),
                conditions, gain, null, 0, null, true, 0, false);
        assertThat(MoteurRegles.evaluer(inactive, mesures("BRONZE", 0, 0, 10))).isEmpty();
        var vide = regle(new RegleCampagne.Cible(false, null, null, null), conditions, gain, null);
        assertThat(MoteurRegles.evaluer(vide, mesures("BRONZE", 0, 0, 10))).isEmpty();
    }
}
