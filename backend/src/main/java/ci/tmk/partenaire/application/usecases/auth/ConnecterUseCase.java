package ci.tmk.partenaire.application.usecases.auth;

import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.services.AccesNumeroService;

/**
 * Connexion par identifiant et mot de passe : gestion seulement (nom d'utilisateur, courriel ou numéro). Un chauffeur
 * ou un prospecteur passe par son numéro et la validation de son téléphone (ADR 0017, 0037).
 */
public class ConnecterUseCase {

    private final KeycloakAuthPort keycloak;
    private final AccesNumeroService acces;

    public ConnecterUseCase(KeycloakAuthPort keycloak, AccesNumeroService acces) {
        this.keycloak = keycloak;
        this.acces = acces;
    }

    public Jetons executer(String identifiant, String motDePasse) {
        if (identifiant == null || identifiant.isBlank() || motDePasse == null || motDePasse.isEmpty()) {
            throw new AuthentificationRefuseeException("IDENTIFIANTS_INVALIDES", "Identifiant ou mot de passe incorrect");
        }
        String telephone = identifiant.contains("@") ? null : Telephones.normaliserIvoirien(identifiant);
        Jetons jetons = keycloak.connecter(telephone != null ? Telephones.identifiantKeycloak(telephone) : identifiant.trim(),
                motDePasse);
        return acces.verifierOuFermer(jetons, keycloak.contenu(jetons.jetonAcces()), keycloak);
    }
}
