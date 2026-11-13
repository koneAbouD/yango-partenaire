package ci.tmk.partenaire.infrastructure.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Codes de connexion par WhatsApp Cloud API (Meta). Désactivé : le code est écrit dans les logs (développement).
 *
 * @param templateName modèle de catégorie AUTHENTICATION (code dans le corps + bouton « copier le code »)
 */
@ConfigurationProperties(prefix = "app.whatsapp")
public record WhatsAppProperties(@DefaultValue("false") boolean enabled,
                                 @DefaultValue("https://graph.facebook.com") String apiUrl,
                                 @DefaultValue("v21.0") String apiVersion, String phoneNumberId, String accessToken,
                                 @DefaultValue("otp_login") String templateName,
                                 @DefaultValue("fr") String templateLanguage) {
}
