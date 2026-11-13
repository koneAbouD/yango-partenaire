package ci.tmk.partenaire.application.usecases.auth;

import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;

/**
 * Connexion par identifiant et mot de passe : gestionnaires et administrateurs (nom d'utilisateur ou courriel),
 * chauffeurs et prospecteurs ayant choisi un mot de passe (leur numéro de téléphone, quelle que soit sa saisie).
 */
public class ConnecterUseCase {

    private final KeycloakAuthPort keycloak;

    public ConnecterUseCase(KeycloakAuthPort keycloak) {
        this.keycloak = keycloak;
    }

    public Jetons executer(String identifiant, String motDePasse) {
        if (identifiant == null || identifiant.isBlank() || motDePasse == null || motDePasse.isEmpty()) {
            throw new AuthentificationRefuseeException("IDENTIFIANTS_INVALIDES", "Identifiant ou mot de passe incorrect");
        }
        String telephone = identifiant.contains("@") ? null : Telephones.normaliserIvoirien(identifiant);
        return keycloak.connecter(telephone != null ? Telephones.identifiantKeycloak(telephone) : identifiant.trim(),
                motDePasse);
    }
}
