package ci.tmk.partenaire.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.infrastructure.config.properties.CorsProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class SecuriteConfigTest {

    private static Jwt jeton(Map<String, Object> claims) {
        return Jwt.withTokenValue("j").header("alg", "none").issuedAt(Instant.now()).claims(c -> c.putAll(claims))
                .build();
    }

    @Test
    void seulsLesRolesDuClientPartenaireComptent() {
        Jwt jwt = jeton(Map.of(
                "realm_access", Map.of("roles", List.of("ADMIN", "GESTIONNAIRE")),
                "resource_access", Map.of(
                        "partenaire-backend", Map.of("roles", List.of("CHAUFFEUR")),
                        "vtc-manager-backend", Map.of("roles", List.of("ADMIN")))));

        assertThat(SecuriteConfig.rolesClient(jwt, "partenaire-backend")).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_CHAUFFEUR");
        assertThat(SecuriteConfig.rolesClient(jeton(Map.of("realm_access", Map.of("roles", List.of("ADMIN")))),
                "partenaire-backend")).isEmpty();
    }

    private static MockHttpServletRequest requete(String origine) {
        MockHttpServletRequest requete = new MockHttpServletRequest("POST", "/api/v1/auth/connexion");
        requete.addHeader("Origin", origine);
        return requete;
    }

    @Test
    void corsFermeParDefautEtOuvertAuxOriginesConfigurees() {
        var fermee = SecuriteConfig.sourceCors(new CorsProperties(List.of(" ", "")))
                .getCorsConfiguration(requete("http://localhost:5050"));
        assertThat(fermee.checkOrigin("http://localhost:5050")).isNull();

        var dev = SecuriteConfig.sourceCors(new CorsProperties(List.of("http://localhost:[*]")))
                .getCorsConfiguration(requete("http://localhost:5050"));
        assertThat(dev.checkOrigin("http://localhost:5050")).isEqualTo("http://localhost:5050");
        assertThat(dev.checkOrigin("https://malveillant.example")).isNull();
    }
}
