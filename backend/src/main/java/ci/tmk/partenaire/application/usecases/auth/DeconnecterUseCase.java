package ci.tmk.partenaire.application.usecases.auth;

import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;

/** Ferme la session Keycloak (hors ligne comprise) : le jeton de rafraîchissement ne sert plus. */
public class DeconnecterUseCase {

    private final KeycloakAuthPort keycloak;

    public DeconnecterUseCase(KeycloakAuthPort keycloak) {
        this.keycloak = keycloak;
    }

    public void executer(String jetonRafraichissement) {
        if (jetonRafraichissement != null && !jetonRafraichissement.isBlank()) {
            keycloak.deconnecter(jetonRafraichissement);
        }
    }
}
