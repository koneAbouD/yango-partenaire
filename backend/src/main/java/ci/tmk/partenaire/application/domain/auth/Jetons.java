package ci.tmk.partenaire.application.domain.auth;

/**
 * Jetons Keycloak remis aux applications par le backend.
 *
 * @param expireDans                durée de validité du jeton d'accès, en secondes
 * @param rafraichissementExpireDans durée du jeton de rafraîchissement ({@code 0} ou {@code null} : session hors
 *                                  ligne, valable tant qu'elle sert)
 * @param jetonAppareil             jeton de la session d'appareil (ADR 0029), après une connexion par numéro ou une
 *                                  réouverture ; {@code null} sinon
 */
public record Jetons(String jetonAcces, String jetonRafraichissement, Long expireDans,
                     Long rafraichissementExpireDans, String jetonAppareil) {

    public Jetons(String jetonAcces, String jetonRafraichissement, Long expireDans, Long rafraichissementExpireDans) {
        this(jetonAcces, jetonRafraichissement, expireDans, rafraichissementExpireDans, null);
    }

    public Jetons avecJetonAppareil(String jeton) {
        return new Jetons(jetonAcces, jetonRafraichissement, expireDans, rafraichissementExpireDans, jeton);
    }
}
