package ci.tmk.partenaire.interfaces.rest.common;

import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.auth.ContenuJeton;
import ci.tmk.partenaire.application.services.AccesNumeroService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Avant tout appel d'un compte mobile (ADR 0037) : son jeton vient bien de la connexion par numéro, et n'est pas
 * antérieur au dernier changement de titulaire de ce numéro. Keycloak, lui, ne connaît que le numéro.
 */
@Component
class VerificationCompteMobile implements HandlerInterceptor, WebMvcConfigurer {

    private final AccesNumeroService acces;

    VerificationCompteMobile(AccesNumeroService acces) {
        this.acces = acces;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registre) {
        registre.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest requete, HttpServletResponse reponse, Object cible) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            acces.verifierJeton(new ContenuJeton(ChauffeurConnecte.telephone(auth), auth.getAuthorities().stream()
                    .map(a -> a.getAuthority().replaceFirst("^ROLE_", "")).collect(Collectors.toSet()),
                    jwt.getClaimAsString("azp"), jwt.getIssuedAt()));
        }
        return true;
    }
}
