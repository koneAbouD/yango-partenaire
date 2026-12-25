package ci.tmk.partenaire.application.domain.auth;

import java.time.Instant;
import java.util.Set;

import ci.tmk.partenaire.application.domain.common.Roles;

/**
 * Ce que porte un jeton Keycloak, pour décider s'il ouvre encore un compte mobile (ADR 0037).
 *
 * @param telephone numéro du compte mobile, {@code null} pour un compte de gestion sans numéro
 * @param roles     rôles du client Partenaire
 * @param client    client Keycloak qui a obtenu le jeton ({@code azp})
 * @param emisLe    émission du jeton, {@code null} si inconnue
 */
public record ContenuJeton(String telephone, Set<String> roles, String client, Instant emisLe) {

    public static final ContenuJeton VIDE = new ContenuJeton(null, Set.of(), null, null);

    public ContenuJeton emisLe(Instant date) {
        return new ContenuJeton(telephone, roles, client, date);
    }

    public boolean gestion() {
        return roles.contains(Roles.ADMIN) || roles.contains(Roles.GESTIONNAIRE)
                || roles.contains(Roles.SUPERVISEUR);
    }
}
