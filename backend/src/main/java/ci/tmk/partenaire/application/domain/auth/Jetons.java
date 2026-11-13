package ci.tmk.partenaire.application.domain.auth;

/**
 * Jetons Keycloak remis aux applications par le backend.
 *
 * @param expireDans                durée de validité du jeton d'accès, en secondes
 * @param rafraichissementExpireDans durée du jeton de rafraîchissement ({@code 0} ou {@code null} : session hors
 *                                  ligne, valable tant qu'elle sert)
 */
public record Jetons(String jetonAcces, String jetonRafraichissement, Long expireDans,
                     Long rafraichissementExpireDans) {
}
