package ci.tmk.partenaire.application.domain.yango;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ImmatriculationsTest {

    @Test
    void ignoreEspacesTiretsEtCasse() {
        assertThat(Immatriculations.normaliser(" 1234 ab-01 ")).isEqualTo("1234AB01");
        assertThat(Immatriculations.correspondent("1234 AB 01", "1234ab01")).isTrue();
        assertThat(Immatriculations.correspondent("1234AB01", "1234AB02")).isFalse();
        assertThat(Immatriculations.normaliser(" - ")).isNull();
        assertThat(Immatriculations.correspondent(null, null)).isFalse();
    }
}
