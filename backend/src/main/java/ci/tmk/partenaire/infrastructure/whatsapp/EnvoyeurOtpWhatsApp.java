package ci.tmk.partenaire.infrastructure.whatsapp;

import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.ports.auth.EnvoyeurOtp;
import ci.tmk.partenaire.infrastructure.config.properties.WhatsAppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Codes de connexion par WhatsApp Cloud API (Meta), comme VTC Manager : modèle de catégorie AUTHENTICATION,
 * code dans le corps et bouton « copier le code ». Désactivé ({@code app.whatsapp.enabled=false}), le code est
 * écrit dans les logs pour tester le parcours sans compte WhatsApp Business.
 */
@Component
class EnvoyeurOtpWhatsApp implements EnvoyeurOtp {

    private static final Logger LOG = LoggerFactory.getLogger(EnvoyeurOtpWhatsApp.class);

    private final RestClient http;
    private final WhatsAppProperties conf;

    EnvoyeurOtpWhatsApp(@Qualifier("restClientAuthentification") RestClient http, WhatsAppProperties conf) {
        this.http = http;
        this.conf = conf;
    }

    @Override
    public void envoyer(String telephone, String code) {
        if (!conf.enabled()) {
            LOG.warn("[WhatsApp désactivé] Code de connexion pour {} : {}", telephone, code);
            return;
        }
        List<Map<String, String>> parametre = List.of(Map.of("type", "text", "text", code));
        Map<String, Object> message = Map.of(
                "messaging_product", "whatsapp",
                // Meta attend le numéro international sans « + ».
                "to", telephone.replaceAll("[^0-9]", ""),
                "type", "template",
                "template", Map.of(
                        "name", conf.templateName(),
                        "language", Map.of("code", conf.templateLanguage()),
                        "components", List.of(
                                Map.of("type", "body", "parameters", parametre),
                                Map.of("type", "button", "sub_type", "url", "index", "0", "parameters", parametre))));
        try {
            http.post().uri(conf.apiUrl() + "/" + conf.apiVersion() + "/" + conf.phoneNumberId() + "/messages")
                    .headers(h -> h.setBearerAuth(conf.accessToken()))
                    .contentType(MediaType.APPLICATION_JSON).body(message).retrieve().toBodilessEntity();
            LOG.info("Code de connexion envoyé par WhatsApp à {}", Telephones.masquer(telephone));
        } catch (RestClientException e) {
            LOG.error("Échec de l'envoi WhatsApp à {} : {}", Telephones.masquer(telephone), e.getMessage());
            throw new ServiceAuthentificationIndisponibleException("Le code n'a pas pu être envoyé par WhatsApp. "
                    + "Réessayez dans quelques instants.", e);
        }
    }
}
