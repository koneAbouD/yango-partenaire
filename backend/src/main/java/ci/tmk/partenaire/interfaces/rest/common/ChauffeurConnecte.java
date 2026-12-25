package ci.tmk.partenaire.interfaces.rest.common;

import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.usecases.chauffeur.GetChauffeursUseCase;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Chauffeur correspondant au jeton courant : son téléphone (claim {@code telephone}, ou nom d'utilisateur
 * Keycloak) est rapproché du téléphone synchronisé depuis Yango.
 */
@Component
public class ChauffeurConnecte {

    public static final String CLAIM_TELEPHONE = "telephone";

    private final GetChauffeursUseCase chauffeurs;

    ChauffeurConnecte(GetChauffeursUseCase chauffeurs) {
        this.chauffeurs = chauffeurs;
    }

    public UUID id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String telephone = telephone(auth);
        return chauffeurs.parTelephone(telephone)
                .map(FicheChauffeur::id)
                .orElseThrow(() -> new ExceptionMetier("PROFIL_CHAUFFEUR_INTROUVABLE",
                        "Aucun chauffeur du parc ne correspond à ce compte"));
    }

    /** Un chauffeur ne peut consulter que ses propres données ; les autres rôles passent. */
    public void verifierAcces(UUID chauffeurId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean chauffeurSeulement = auth != null && auth.getAuthorities().stream()
                .allMatch(a -> a.getAuthority().equals("ROLE_CHAUFFEUR") || !a.getAuthority().startsWith("ROLE_"));
        if (chauffeurSeulement && !id().equals(chauffeurId)) {
            throw new AccessDeniedException("Accès réservé au chauffeur concerné");
        }
    }

    /**
     * Téléphone de l'utilisateur connecté : claim {@code telephone}, sinon nom d'utilisateur Keycloak au format
     * VTC Manager ({@code 2250701020304}), dont le realm partagé ne déclare pas l'attribut.
     */
    public static String telephone(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return null;
        }
        String claim = jwt.getClaimAsString(CLAIM_TELEPHONE);
        if (claim != null && !claim.isBlank()) {
            return claim;
        }
        return Telephones.normaliserIvoirien(jwt.getClaimAsString("preferred_username"));
    }

    public static boolean estGestionnaire(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_GESTIONNAIRE") || a.getAuthority().equals("ROLE_ADMIN"));
    }
}
