package ci.tmk.partenaire.application.usecases.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import ci.tmk.partenaire.application.domain.auth.ParametresAuthentification;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/** Connexion par code WhatsApp fermée en service (ADR 0037) : ni envoi, ni vérification. */
class ConnexionParCodeFermeeTest {

    private static final ParametresAuthentification FERMEE =
            new ParametresAuthentification(false, 6, Duration.ofMinutes(5), 5, 5);

    @Test
    void aucunCodeNEstEnvoyeNiVerifie() {
        var demande = new DemanderCodeOtpUseCase(null, null, null, null, FERMEE, null, null);
        var verification = new VerifierCodeOtpUseCase(null, null, null, null, FERMEE, null, null);

        assertThatThrownBy(() -> demande.executer("0700000000")).isInstanceOf(ExceptionMetier.class)
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("CODE_DESACTIVE");
        assertThatThrownBy(() -> verification.executer("0700000000", "123456")).isInstanceOf(ExceptionMetier.class)
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("CODE_DESACTIVE");
    }

    @Test
    void laConfigurationDeServiceLaFerme() {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        assertThat(yaml.getObject()).containsEntry("auth.otp.active", false);
    }
}
