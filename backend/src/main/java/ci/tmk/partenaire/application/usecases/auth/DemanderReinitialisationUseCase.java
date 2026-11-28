package ci.tmk.partenaire.application.usecases.auth;

import ci.tmk.partenaire.application.ports.auth.KeycloakAdminPort;

/** Mot de passe oublié (gestionnaires) : courriel de réinitialisation envoyé par Keycloak, réponse neutre. */
public class DemanderReinitialisationUseCase {

    private final KeycloakAdminPort admin;

    public DemanderReinitialisationUseCase(KeycloakAdminPort admin) {
        this.admin = admin;
    }

    public void executer(String email) {
        if (email != null && email.contains("@")) {
            admin.envoyerReinitialisation(email.trim());
        }
    }
}
