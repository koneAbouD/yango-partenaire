package ci.tmk.partenaire.application.domain.auth;

import java.util.UUID;

/**
 * Qui accepte ou refuse une connexion sur un nouveau téléphone (ADR 0017).
 *
 * @param prospecteurId prospecteur qui décide ; {@code null} pour la gestion
 * @param identifiant   utilisateur tracé dans l'audit
 */
public record DecideurConnexion(UUID prospecteurId, String identifiant) {

    public static DecideurConnexion gestion(String identifiant) {
        return new DecideurConnexion(null, identifiant);
    }
}
