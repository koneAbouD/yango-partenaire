package ci.tmk.partenaire.notification.internal;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param sms configuration de la passerelle SMS ; {@code fournisseur = JOURNAL} n'envoie rien (développement)
 */
@ConfigurationProperties(prefix = "notification")
record NotificationProperties(
        @DefaultValue({"1m", "5m", "30m", "2h"}) List<Duration> delaisTentatives,
        @DefaultValue("50") int tailleLot,
        @DefaultValue Sms sms,
        @DefaultValue("https://partenaire.example/payer") String lienPaiement) {

    record Sms(@DefaultValue("JOURNAL") String fournisseur, String url, String jeton,
               @DefaultValue("PARTENAIRE") String expediteur) {
    }
}
