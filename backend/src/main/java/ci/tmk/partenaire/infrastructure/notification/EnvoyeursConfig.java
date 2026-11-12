package ci.tmk.partenaire.infrastructure.notification;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.ports.notification.EnvoyeurCanal;
import ci.tmk.partenaire.infrastructure.config.properties.NotificationProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Envoyeurs par défaut. Le fournisseur SMS est à retenir (section 12) : passerelle HTTP générique ou journal.
 * Push (FCM) et WhatsApp Business sont journalisés tant que leurs comptes ne sont pas configurés (ADR 0007).
 */
@Configuration
class EnvoyeursConfig {

    private static final Logger LOG = LoggerFactory.getLogger(EnvoyeursConfig.class);

    @Bean
    List<EnvoyeurCanal> envoyeurs(NotificationProperties proprietes, ObjectMapper objectMapper) {
        List<EnvoyeurCanal> envoyeurs = new ArrayList<>();
        envoyeurs.add("HTTP".equalsIgnoreCase(proprietes.sms().fournisseur())
                ? new SmsHttp(proprietes.sms(), objectMapper) : journal(Canal.SMS));
        envoyeurs.add(journal(Canal.PUSH));
        envoyeurs.add(journal(Canal.WHATSAPP));
        return envoyeurs;
    }

    static EnvoyeurCanal journal(Canal canal) {
        return new EnvoyeurCanal() {
            @Override
            public Canal canal() {
                return canal;
            }

            @Override
            public void envoyer(String telephone, List<String> jetonsPush, String titre, String contenu) {
                LOG.info("[{} non envoyé — mode JOURNAL] {} ({} appareil(s)) : {} — {}", canal, telephone,
                        jetonsPush.size(), titre, contenu);
            }
        };
    }

    /** Passerelle SMS HTTP générique : POST JSON {@code {to, from, text}}, jeton Bearer. */
    static final class SmsHttp implements EnvoyeurCanal {

        private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        private final NotificationProperties.Sms conf;
        private final ObjectMapper objectMapper;

        SmsHttp(NotificationProperties.Sms conf, ObjectMapper objectMapper) {
            this.conf = conf;
            this.objectMapper = objectMapper;
        }

        @Override
        public Canal canal() {
            return Canal.SMS;
        }

        @Override
        public void envoyer(String telephone, List<String> jetonsPush, String titre, String contenu) {
            if (telephone == null) {
                throw new IllegalStateException("Téléphone du destinataire inconnu");
            }
            try {
                String corps = objectMapper.writeValueAsString(
                        Map.of("to", telephone, "from", conf.expediteur(), "text", contenu));
                HttpRequest requete = HttpRequest.newBuilder(URI.create(conf.url()))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + conf.jeton())
                        .POST(HttpRequest.BodyPublishers.ofString(corps))
                        .build();
                int statut = client.send(requete, HttpResponse.BodyHandlers.discarding()).statusCode();
                if (statut >= 300) {
                    throw new IllegalStateException("Passerelle SMS : HTTP " + statut);
                }
            } catch (JsonProcessingException e) {
                throw new IllegalStateException(e);
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Passerelle SMS injoignable : " + e.getMessage(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Envoi SMS interrompu", e);
            }
        }
    }
}
