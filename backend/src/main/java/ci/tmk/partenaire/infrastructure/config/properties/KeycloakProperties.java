package ci.tmk.partenaire.infrastructure.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Authentification par le backend (ADR 0013), comme VTC Manager.
 *
 * @param authServerUrl adresse de Keycloak vue par le backend (réseau interne en production)
 * @param clientId      client confidentiel des connexions par mot de passe et des rafraîchissements
 * @param admin         compte de service : gestion des comptes, échange de jetons après un code OTP
 */
@ConfigurationProperties(prefix = "app.keycloak")
public record KeycloakProperties(String authServerUrl, String realm, String clientId, String clientSecret,
                                 Admin admin) {

    public record Admin(String clientId, String clientSecret) {
    }

    public String urlRealm() {
        return authServerUrl.replaceAll("/+$", "") + "/realms/" + realm;
    }

    public String urlAdmin() {
        return authServerUrl.replaceAll("/+$", "") + "/admin/realms/" + realm;
    }
}
