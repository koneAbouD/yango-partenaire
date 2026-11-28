package ci.tmk.partenaire.application.usecases.auth;

import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;

public class RafraichirJetonsUseCase {

    private final KeycloakAuthPort keycloak;

    public RafraichirJetonsUseCase(KeycloakAuthPort keycloak) {
        this.keycloak = keycloak;
    }

    public Jetons executer(String jetonRafraichissement) {
        if (jetonRafraichissement == null || jetonRafraichissement.isBlank()) {
            throw new AuthentificationRefuseeException("SESSION_EXPIREE", "Session expirée, reconnectez-vous.");
        }
        return keycloak.rafraichir(jetonRafraichissement);
    }
}
