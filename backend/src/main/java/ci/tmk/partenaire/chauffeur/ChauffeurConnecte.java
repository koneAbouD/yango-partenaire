package ci.tmk.partenaire.chauffeur;

import java.util.UUID;

import ci.tmk.partenaire.commun.ExceptionMetier;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Chauffeur correspondant au jeton courant : le claim {@code telephone} (attribut Keycloak, renseigné par la
 * connexion OTP SMS) est rapproché du téléphone synchronisé depuis Yango.
 */
@Component
public class ChauffeurConnecte {

    public static final String CLAIM_TELEPHONE = "telephone";

    private final ChauffeurService chauffeurs;

    ChauffeurConnecte(ChauffeurService chauffeurs) {
        this.chauffeurs = chauffeurs;
    }

    public UUID id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String telephone = auth != null && auth.getPrincipal() instanceof Jwt jwt
                ? jwt.getClaimAsString(CLAIM_TELEPHONE) : null;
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
            throw new org.springframework.security.access.AccessDeniedException("Accès réservé au chauffeur concerné");
        }
    }
}
