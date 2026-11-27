package ci.tmk.partenaire.infrastructure.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.application.domain.common.Roles;

import ci.tmk.partenaire.infrastructure.config.properties.CorsProperties;
import ci.tmk.partenaire.infrastructure.config.properties.KeycloakProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Ressource OAuth2 : jetons émis par le Keycloak de VTC Manager (realm partagé, ADR 0013). Les rôles de
 * l'application sont ceux du client Partenaire ({@code resource_access.<client>.roles}) : les rôles du realm,
 * propres à VTC Manager, ne donnent aucun droit ici.
 */
@Configuration
@EnableMethodSecurity
class SecuriteConfig {

    @Bean
    SecurityFilterChain filtreSecurite(HttpSecurity http, KeycloakProperties keycloak, CorsProperties cors)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(c -> c.configurationSource(sourceCors(cors)))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        // Connexion par le backend (ADR 0013) : seul le choix d'un mot de passe exige d'être connecté.
                        .requestMatchers("/api/v1/auth/mot-de-passe").authenticated()
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/**").hasRole(Roles.ADMIN)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(convertisseurKeycloak(keycloak.clientId()))));
        return http.build();
    }

    /** Liste vide (production) : aucune origine navigateur autorisée hors de celle de l'API. */
    static CorsConfigurationSource sourceCors(CorsProperties cors) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(cors.originesAutorisees());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Location"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    static Converter<Jwt, AbstractAuthenticationToken> convertisseurKeycloak(String clientId) {
        return jwt -> new JwtAuthenticationToken(jwt, rolesClient(jwt, clientId), jwt.getClaimAsString("preferred_username"));
    }

    @SuppressWarnings("unchecked")
    static Collection<GrantedAuthority> rolesClient(Jwt jwt, String clientId) {
        Map<String, Object> resourceAccess = jwt.getClaimAsMap("resource_access");
        if (resourceAccess == null || !(resourceAccess.get(clientId) instanceof Map<?, ?> client)
                || !(client.get("roles") instanceof List<?> roles)) {
            return List.of();
        }
        return ((List<String>) roles).stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
