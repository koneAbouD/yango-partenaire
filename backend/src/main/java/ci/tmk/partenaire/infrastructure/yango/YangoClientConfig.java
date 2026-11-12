package ci.tmk.partenaire.infrastructure.yango;

import java.net.http.HttpClient;

import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.infrastructure.config.properties.YangoProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestClient;

@Configuration
class YangoClientConfig {

    @Bean
    HttpYangoFleetClient httpYangoFleetClient(YangoProperties proprietes, ObjectMapper objectMapper,
                                              CircuitBreakerRegistry disjoncteurs, RateLimiterRegistry limiteurs) {
        ObjectMapper mapperYango = objectMapper.copy()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .setSerializationInclusion(JsonInclude.Include.NON_NULL)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        // Pas de suivi automatique des redirections : un 308 sur un POST doit être signalé, pas rejoué.
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(proprietes.timeoutConnexion())
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        JdkClientHttpRequestFactory fabrique = new JdkClientHttpRequestFactory(httpClient);
        fabrique.setReadTimeout(proprietes.timeoutLecture());

        RestClient restClient = RestClient.builder()
                .baseUrl(proprietes.baseUrl())
                .requestFactory(fabrique)
                .defaultHeader("X-Client-ID", valeur(proprietes.clientId()))
                .defaultHeader("X-API-Key", valeur(proprietes.apiKey()))
                .defaultHeader("Accept-Language", proprietes.langue())
                .messageConverters(convertisseurs -> {
                    convertisseurs.removeIf(c -> c instanceof MappingJackson2HttpMessageConverter);
                    // En tête de liste : sinon un convertisseur YAML présent sur le classpath peut être choisi.
                    convertisseurs.addFirst(new MappingJackson2HttpMessageConverter(mapperYango));
                })
                .build();

        return new HttpYangoFleetClient(restClient, mapperYango, proprietes,
                disjoncteurs.circuitBreaker("yango"), limiteurs.rateLimiter("yango"));
    }

    @Bean
    @Primary
    YangoFleetClient yangoFleetClient(YangoProperties proprietes, HttpYangoFleetClient http) {
        return proprietes.mode() == YangoProperties.Mode.MANUEL ? new ManuelYangoFleetClient(http) : http;
    }

    private static String valeur(String secret) {
        return secret == null ? "" : secret;
    }
}
