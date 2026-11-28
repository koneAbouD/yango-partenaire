package ci.tmk.partenaire.infrastructure.keycloak;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
class KeycloakConfig {

    /** Client HTTP des appels Keycloak et WhatsApp (HTTP/1.1, délais courts : un écran de connexion attend). */
    @Bean
    RestClient restClientAuthentification(RestClient.Builder builder) {
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory fabrique = new JdkClientHttpRequestFactory(http);
        fabrique.setReadTimeout(Duration.ofSeconds(15));
        return builder.requestFactory(fabrique).build();
    }
}
