package ci.tmk.partenaire.interfaces.rest.auth.dto.response;

/** Jetons Keycloak ; {@code rafraichissementExpireDans} vaut 0 pour une session hors ligne. */
public record JetonsResponse(String jetonAcces, String jetonRafraichissement, Long expireDans,
                             Long rafraichissementExpireDans) {
}
