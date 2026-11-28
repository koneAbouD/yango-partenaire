package ci.tmk.partenaire.application.domain.auth;

import java.util.Set;

/**
 * Personne autorisée à se connecter par code OTP : chauffeur actif du parc et/ou prospecteur actif.
 *
 * @param keycloakUserId {@code null} tant que le compte n'a pas été créé dans Keycloak
 * @param roles          rôles realm à porter ({@code CHAUFFEUR}, {@code PROSPECTEUR})
 */
public record CompteMobile(String telephone, String prenom, String nom, String keycloakUserId, Set<String> roles) {
}
