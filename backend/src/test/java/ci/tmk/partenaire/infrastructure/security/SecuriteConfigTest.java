package ci.tmk.partenaire.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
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
}
