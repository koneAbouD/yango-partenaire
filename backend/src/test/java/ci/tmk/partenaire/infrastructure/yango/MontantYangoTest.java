package ci.tmk.partenaire.infrastructure.yango;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MontantYangoTest {

    @Test
    void convertitUnMontantEntierEnChaineYango() {
        assertThat(MontantYango.versYango(5000)).isEqualTo("5000");
        assertThat(MontantYango.versYango(-2000)).isEqualTo("-2000");
    }

    @Test
    void litLesMontantsAQuatreDecimales() {
        assertThat(MontantYango.depuisYango("1050.0000")).isEqualTo(1050L);
        assertThat(MontantYango.depuisYango("-500.0000")).isEqualTo(-500L);
        assertThat(MontantYango.depuisYango("12")).isEqualTo(12L);
    }

    @Test
    void arronditSansRefuserUnePartieDecimaleNonNulle() {
        assertThat(MontantYango.depuisYango("1050.5000")).isEqualTo(1051L);
        assertThat(MontantYango.depuisYango("1050.4999")).isEqualTo(1050L);
    }

    @Test
    void valeurAbsente() {
        assertThat(MontantYango.depuisYango(null)).isNull();
        assertThat(MontantYango.depuisYangoOuZero(" ")).isZero();
    }
}
