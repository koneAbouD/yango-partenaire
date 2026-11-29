package ci.tmk.partenaire.interfaces.rest.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Jetons Keycloak ; {@code rafraichissementExpireDans} vaut 0 pour une session hors ligne. {@code jetonAppareil}
 * (ADR 0029) n'accompagne qu'une connexion par numéro ou une réouverture : à ranger dans le coffre du code.
 */
public record JetonsResponse(String jetonAcces, String jetonRafraichissement, Long expireDans,
                             Long rafraichissementExpireDans,
                             @JsonInclude(JsonInclude.Include.NON_NULL) String jetonAppareil) {
}
