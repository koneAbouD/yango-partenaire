package ci.tmk.partenaire.application.usecases.auth;

import ci.tmk.partenaire.application.domain.auth.ContenuJeton;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.services.AccesNumeroService;

/**
 * Renouvelle les jetons. Une session ouverte avant que le numéro change de titulaire s'arrête ici (ADR 0037) : c'est
 * la date du jeton présenté qui compte, celui de Keycloak étant toujours neuf.
 */
public class RafraichirJetonsUseCase {

    private final KeycloakAuthPort keycloak;
    private final AccesNumeroService acces;

    public RafraichirJetonsUseCase(KeycloakAuthPort keycloak, AccesNumeroService acces) {
        this.keycloak = keycloak;
        this.acces = acces;
    }

    public Jetons executer(String jetonRafraichissement) {
        if (jetonRafraichissement == null || jetonRafraichissement.isBlank()) {
            throw new AuthentificationRefuseeException("SESSION_EXPIREE", "Session expirée, reconnectez-vous.");
        }
        Jetons jetons = keycloak.rafraichir(jetonRafraichissement);
        // Contenu du jeton présenté lu après coup : Keycloak vient d'en vérifier la signature.
        ContenuJeton contenu = keycloak.contenu(jetons.jetonAcces())
                .emisLe(keycloak.contenu(jetonRafraichissement).emisLe());
        return acces.verifierOuFermer(jetons, contenu, keycloak);
    }
}
