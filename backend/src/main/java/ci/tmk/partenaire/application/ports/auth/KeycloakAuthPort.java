package ci.tmk.partenaire.application.ports.auth;

import ci.tmk.partenaire.application.domain.auth.ContenuJeton;
import ci.tmk.partenaire.application.domain.auth.Jetons;

/** Point de jetons Keycloak. Le backend est le seul à parler à Keycloak (ADR 0013). */
public interface KeycloakAuthPort {

    /** Identifiant + mot de passe (gestionnaires, chauffeurs ayant choisi un mot de passe) ; session hors ligne. */
    Jetons connecter(String identifiant, String motDePasse);

    /** Jetons pour un utilisateur sans son mot de passe (après un code OTP vérifié) : échange de jetons. */
    Jetons emettrePour(String keycloakUserId);

    Jetons rafraichir(String jetonRafraichissement);

    void deconnecter(String jetonRafraichissement);

    /** Contenu d'un jeton reçu de Keycloak, sans vérifier sa signature ; vide s'il est illisible. */
    ContenuJeton contenu(String jeton);
}
