package ci.tmk.partenaire.application.domain.yango;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ImmatriculationsTest {

    @Test
    void formatsIvoiriensAdmisEtNormalises() {
        assertThat(Immatriculations.valide("AB-123-AB-01")).isEqualTo("AB123AB01");
        assertThat(Immatriculations.valide(" ab 123 ab 01 ")).isEqualTo("AB123AB01");
        assertThat(Immatriculations.valide("123456WWCI01")).isEqualTo("123456WWCI01");
        assertThat(Immatriculations.valide("123456 WW CI 01")).isEqualTo("123456WWCI01");
        assertThat(Immatriculations.valide("1234 AB 01")).isEqualTo("1234AB01");
    }

    @Test
    void saisiesFantaisistesRefusees() {
        assertThat(Immatriculations.valide("AAAAAA")).isNull();
        assertThat(Immatriculations.valide("123")).isNull();
        assertThat(Immatriculations.valide("AB-123-AB")).isNull();
        assertThat(Immatriculations.valide("AB-1234-AB-01")).isNull();
        assertThat(Immatriculations.valide("123456XXCI01")).isNull();
        assertThat(Immatriculations.valide("")).isNull();
        assertThat(Immatriculations.valide(null)).isNull();
    }

    @Test
    void variantesDeRechercheChezYango() {
        assertThat(Immatriculations.variantesRecherche("AB123AB01"))
                .containsExactly("AB123AB01", "AB-123-AB-01", "AB 123 AB 01", "123");
        assertThat(Immatriculations.variantesRecherche("ab/123.ab 01"))
                .containsExactly("AB/123.AB 01", "AB123AB01", "AB-123-AB-01", "AB 123 AB 01", "123");
        assertThat(Immatriculations.variantesRecherche("123456 WW CI 01"))
                .containsExactly("123456 WW CI 01", "123456WWCI01", "123456-WW-CI-01", "123456");
        assertThat(Immatriculations.variantesRecherche(" ")).isEmpty();
    }

    @Test
    void lesPlaquesSeCorrespondentQuelleQueSoitLaPonctuation() {
        assertThat(Immatriculations.correspondent("AB-123-AB-01", "AB123AB01")).isTrue();
        assertThat(Immatriculations.correspondent("AB123AB01", "ab 123/ab.01")).isTrue();
        assertThat(Immatriculations.correspondent("AB123AB01", "AB123AB02")).isFalse();
    }
}
