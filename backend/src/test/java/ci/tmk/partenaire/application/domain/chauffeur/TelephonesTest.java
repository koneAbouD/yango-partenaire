package ci.tmk.partenaire.application.domain.chauffeur;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TelephonesTest {

    @ParameterizedTest
    @CsvSource(value = {"07 01 02 03 04|+2250701020304", "00225 07-01-02-03-04|+2250701020304",
            "+225 0701020304|+2250701020304", "0701|null", "abc|null", "+33612345678|null"}, delimiter = '|',
            nullValues = "null")
    void numerosIvoiriens(String saisi, String attendu) {
        assertThat(Telephones.normaliserIvoirien(saisi)).isEqualTo(attendu);
    }

    @ParameterizedTest
    @CsvSource({"+2250701020304, ••••••••••0304", "12, ''"})
    void masque(String telephone, String attendu) {
        assertThat(Telephones.masquer(telephone)).isEqualTo(attendu);
    }

    @Test
    void nomUtilisateurKeycloakAuFormatVtcManager() {
        assertThat(Telephones.normaliserIvoirien("2250701020304")).isEqualTo("+2250701020304");
        assertThat(Telephones.identifiantKeycloak("+2250701020304")).isEqualTo("2250701020304");
    }
}
