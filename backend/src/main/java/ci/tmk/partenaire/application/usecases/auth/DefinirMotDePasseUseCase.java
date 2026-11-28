package ci.tmk.partenaire.application.usecases.auth;

import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.auth.KeycloakAdminPort;

/**
 * Un chauffeur ou un prospecteur connecté par code choisit un mot de passe, pour se connecter ensuite sans
 * attendre de code (numéro + mot de passe).
 */
public class DefinirMotDePasseUseCase {

    static final int LONGUEUR_MIN = 10;

    private final KeycloakAdminPort admin;

    public DefinirMotDePasseUseCase(KeycloakAdminPort admin) {
        this.admin = admin;
    }

    public void executer(String keycloakUserId, String motDePasse) {
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MIN) {
            throw new ExceptionMetier("MOT_DE_PASSE_TROP_COURT",
                    "Le mot de passe doit compter au moins " + LONGUEUR_MIN + " caractères.");
        }
        admin.definirMotDePasse(keycloakUserId, motDePasse);
    }
}
