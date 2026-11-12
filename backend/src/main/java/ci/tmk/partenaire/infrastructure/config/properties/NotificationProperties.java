package ci.tmk.partenaire.infrastructure.config.properties;

import java.time.Duration;
import java.util.List;

import ci.tmk.partenaire.application.domain.notification.ParametresNotification;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param sms configuration de la passerelle SMS ; {@code fournisseur = JOURNAL} n'envoie rien (développement)
 */
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
        @DefaultValue({"1m", "5m", "30m", "2h"}) List<Duration> delaisTentatives,
        @DefaultValue("50") int tailleLot,
        @DefaultValue Sms sms,
        @DefaultValue("https://partenaire.example/payer") String lienPaiement) {

    public ParametresNotification versDomaine() {
        return new ParametresNotification(delaisTentatives, tailleLot, lienPaiement);
    }

    public record Sms(@DefaultValue("JOURNAL") String fournisseur, String url, String jeton,
               @DefaultValue("PARTENAIRE") String expediteur) {
    }
}
