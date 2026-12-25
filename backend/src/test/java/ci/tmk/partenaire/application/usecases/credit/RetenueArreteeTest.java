package ci.tmk.partenaire.application.usecases.credit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Properties;

import ci.tmk.partenaire.application.domain.credit.ParametresCredit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/** ADR 0036 : la retenue automatique est arrêtée hors des tests qui la réactivent. */
class RetenueArreteeTest {

    /** En pleine plage horaire (midi à Abidjan). */
    private static final Clock MIDI = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void arreteeElleNeLitNiNEcritRien() {
        var conf = new ParametresCredit(10_000, 30_000, 3, 7,
                new ParametresCredit.Retenue(false, 1_000, 500, 6, 23, Duration.ZERO),
                new ParametresCredit.Contentieux(15, 30));
        // Aucun collaborateur : le moindre accès à la base ou à Yango échouerait.
        var retenue = new ExecuterRetenueAutomatiqueUseCase(null, null, null, null, null, null, conf, MIDI);

        assertThat(retenue.executerSiPlageHoraire()).isZero();
        assertThat(retenue.executer()).isZero();
    }

    @Test
    void arreteeDansLaConfigurationLivree() {
        assertThat(proprietes("application.yml")).containsEntry("credit.retenue.active", false);
        assertThat(proprietes("application-dev.yml")).doesNotContainKey("credit.retenue.active");
        assertThat(proprietes("application-prod.yml")).doesNotContainKey("credit.retenue.active");
    }

    private static Properties proprietes(String fichier) {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource(fichier));
        return yaml.getObject();
    }
}
