package ci.tmk.partenaire.interfaces.rest.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ChauffeurConnecteTest {

    private static JwtAuthenticationToken auth(Map<String, Object> claims) {
        return new JwtAuthenticationToken(Jwt.withTokenValue("j").header("alg", "none").issuedAt(Instant.now())
                .claims(c -> c.putAll(claims)).build());
    }

    @Test
    void telephoneDuClaimSinonDuNomUtilisateurVtc() {
        assertThat(ChauffeurConnecte.telephone(auth(Map.of("telephone", "+2250701020304",
                "preferred_username", "gestionnaire.a")))).isEqualTo("+2250701020304");
        assertThat(ChauffeurConnecte.telephone(auth(Map.of("preferred_username", "2250701020304"))))
                .isEqualTo("+2250701020304");
        assertThat(ChauffeurConnecte.telephone(auth(Map.of("preferred_username", "gestionnaire.a")))).isNull();
        assertThat(ChauffeurConnecte.telephone(null)).isNull();
    }
}
