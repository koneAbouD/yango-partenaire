package ci.tmk.partenaire.infrastructure.config.properties;

import java.time.Duration;

import ci.tmk.partenaire.application.domain.auth.ParametresAuthentification;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "auth.otp")
public record AuthentificationProperties(@DefaultValue("false") boolean active,
                                         @DefaultValue("6") int longueur, @DefaultValue("5m") Duration duree,
                                         @DefaultValue("5") int envoisParHeure,
                                         @DefaultValue("5") int tentativesMax) {

    public ParametresAuthentification versDomaine() {
        return new ParametresAuthentification(active, longueur, duree, envoisParHeure, tentativesMax);
    }
}
