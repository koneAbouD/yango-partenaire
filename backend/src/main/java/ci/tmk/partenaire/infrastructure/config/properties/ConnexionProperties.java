package ci.tmk.partenaire.infrastructure.config.properties;

import java.time.Duration;

import ci.tmk.partenaire.application.domain.auth.ParametresConnexion;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code auth.connexion} : plafond des connexions par numéro (ADR 0015) et session d'appareil (ADR 0029). */
@ConfigurationProperties(prefix = "auth.connexion")
public record ConnexionProperties(@DefaultValue("5") int tentativesParNumero, @DefaultValue("20") int tentativesParIp,
                                  @DefaultValue("15m") Duration fenetre,
                                  @DefaultValue("15m") Duration dureeValidation,
                                  @DefaultValue("90d") Duration dureeSessionAppareil) {

    public ParametresConnexion versDomaine() {
        return new ParametresConnexion(tentativesParNumero, tentativesParIp, fenetre, dureeValidation,
                dureeSessionAppareil);
    }
}
