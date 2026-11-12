package ci.tmk.partenaire.interfaces.rest.common;

import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.usecases.prospection.GererProspecteursUseCase;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** Prospecteur correspondant au jeton courant (claim {@code telephone}, connexion OTP SMS). */
@Component
public class ProspecteurConnecte {

    private final GererProspecteursUseCase prospecteurs;

    ProspecteurConnecte(GererProspecteursUseCase prospecteurs) {
        this.prospecteurs = prospecteurs;
    }

    public UUID id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String telephone = auth != null && auth.getPrincipal() instanceof Jwt jwt
                ? jwt.getClaimAsString(ChauffeurConnecte.CLAIM_TELEPHONE) : null;
        return prospecteurs.parTelephone(telephone)
                .map(Prospecteur::id)
                .orElseThrow(() -> new ExceptionMetier("PROFIL_PROSPECTEUR_INTROUVABLE",
                        "Aucun prospecteur ne correspond à ce compte"));
    }
}
