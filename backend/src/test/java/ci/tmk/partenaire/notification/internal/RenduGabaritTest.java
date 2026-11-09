package ci.tmk.partenaire.notification.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;

class RenduGabaritTest {

    @Test
    void remplaceLesVariablesAvecFormatFrancais() {
        String texte = NotificationsImpl.rendre("Rappel : {montant} FCFA avant le {date}.{retenue}",
                Map.of("montant", 12500L, "date", Instant.parse("2026-11-10T18:30:00Z"), "retenue", ""));
        assertThat(texte).isEqualTo("Rappel : 12 500 FCFA avant le 10/11/2026 à 18h30.");
    }

    @Test
    void variableAbsenteRemplaceeParVide() {
        assertThat(NotificationsImpl.rendre("Bonjour {chauffeur} !", Map.of())).isEqualTo("Bonjour  !");
    }
}
