package ci.tmk.partenaire.infrastructure.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code notification.push} : notifications push par Firebase Cloud Messaging, comme VTC Manager. Désactivé, le
 * message est journalisé au lieu d'être envoyé : toute la chaîne reste testable sans projet Firebase.
 *
 * @param credentialsBase64 clé de compte de service encodée en base64 (production, via le {@code .env})
 * @param credentialsPath   ou chemin du fichier de clé (développement) ; jamais versionné
 * @param dryRun            fait valider le message par FCM sans le remettre aux appareils
 */
@ConfigurationProperties(prefix = "notification.push")
public record PushProperties(@DefaultValue("false") boolean enabled, String credentialsBase64, String credentialsPath,
                             @DefaultValue("false") boolean dryRun) {
}
