package ci.tmk.partenaire.infrastructure.notification;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import ci.tmk.partenaire.infrastructure.config.properties.PushProperties;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Initialisation du SDK Firebase, seulement quand l'envoi push est activé (repris de VTC Manager). La clé de compte
 * de service n'est jamais journalisée.
 */
@Configuration
@ConditionalOnProperty(name = "notification.push.enabled", havingValue = "true")
class FirebaseConfig {

    private static final Logger LOG = LoggerFactory.getLogger(FirebaseConfig.class);

    @Bean
    FirebaseMessaging firebaseMessaging(PushProperties conf) throws IOException {
        try (InputStream cle = ouvrirCle(conf)) {
            FirebaseOptions options = FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(cle)).build();
            // getApps() d'abord : au rechargement du contexte (tests), réinitialiser lèverait IllegalStateException.
            FirebaseApp app = FirebaseApp.getApps().isEmpty() ? FirebaseApp.initializeApp(options)
                    : FirebaseApp.getInstance();
            LOG.info("Firebase initialisé : envoi des notifications push actif");
            return FirebaseMessaging.getInstance(app);
        }
    }

    private static InputStream ouvrirCle(PushProperties conf) throws IOException {
        if (conf.credentialsBase64() != null && !conf.credentialsBase64().isBlank()) {
            return new ByteArrayInputStream(Base64.getDecoder().decode(conf.credentialsBase64().trim()));
        }
        if (conf.credentialsPath() != null && !conf.credentialsPath().isBlank()) {
            Path fichier = Path.of(conf.credentialsPath()).toAbsolutePath();
            if (!Files.isReadable(fichier)) {
                throw new IllegalStateException("Clé de compte de service Firebase introuvable : " + fichier
                        + " (notification.push.credentials-path). Corrigez FCM_CREDENTIALS_PATH ou démarrez avec "
                        + "PUSH_ENABLED=false.");
            }
            return Files.newInputStream(fichier);
        }
        throw new IllegalStateException("notification.push.enabled=true sans clé de compte de service "
                + "(FCM_CREDENTIALS_B64 ou FCM_CREDENTIALS_PATH).");
    }
}
