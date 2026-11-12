package ci.tmk.partenaire.application.domain.fidelite;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

class ClassementNiveauTest {

    private static ParametresNiveau niveau(String code, int ordre, int seuil) {
        return new ParametresNiveau(code, ordre, code, seuil, 10_000, Duration.ofHours(48), 1, false, BigDecimal.ONE, null);
    }

    /** Grille de la section 5.2, volontairement dans le désordre. */
    private static final List<ParametresNiveau> GRILLE = List.of(niveau("OR", 3, 150), niveau("BRONZE", 1, 0),
            niveau("PLATINE", 4, 250), niveau("ARGENT", 2, 80));

    @Test
    void niveauSelonLesCoursesDuMois() {
        assertThat(ClassementNiveau.classer(GRILLE, 0, false).code()).isEqualTo("BRONZE");
        assertThat(ClassementNiveau.classer(GRILLE, 79, false).code()).isEqualTo("BRONZE");
        assertThat(ClassementNiveau.classer(GRILLE, 80, false).code()).isEqualTo("ARGENT");
        assertThat(ClassementNiveau.classer(GRILLE, 150, false).code()).isEqualTo("OR");
        assertThat(ClassementNiveau.classer(GRILLE, 250, false).code()).isEqualTo("PLATINE");
    }

    @Test
    void unRetardFaitDescendreDUnNiveauJamaisSousBronze() {
        assertThat(ClassementNiveau.classer(GRILLE, 260, true).code()).isEqualTo("OR");
        assertThat(ClassementNiveau.classer(GRILLE, 90, true).code()).isEqualTo("BRONZE");
        assertThat(ClassementNiveau.classer(GRILLE, 10, true).code()).isEqualTo("BRONZE");
    }

    @Test
    void niveauSuivant() {
        assertThat(ClassementNiveau.suivant(GRILLE, "ARGENT").code()).isEqualTo("OR");
        assertThat(ClassementNiveau.suivant(GRILLE, "PLATINE")).isNull();
    }
}
