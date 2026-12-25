package ci.tmk.partenaire.interfaces.rest.common;

import ci.tmk.partenaire.application.domain.common.Roles;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Identifiant de l'utilisateur pour l'audit et les champs {@code cree_par}. */
public final class UtilisateurCourant {

    private UtilisateurCourant() {
    }

    public static boolean estAdministrateur() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + Roles.ADMIN));
    }

    public static String identifiant() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return Roles.SYSTEME;
        }
        if (auth.getPrincipal() instanceof Jwt jwt) {
            String nom = jwt.getClaimAsString("preferred_username");
            return nom != null ? nom : jwt.getSubject();
        }
        return auth.getName();
    }
}
