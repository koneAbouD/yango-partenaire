package ci.tmk.partenaire.application.domain.auth;

import java.util.UUID;

/**
 * Qui accepte ou refuse une connexion sur un nouveau téléphone (ADR 0017).
 *
 * @param prospecteurId prospecteur qui décide ; {@code null} pour la gestion
 * @param identifiant   utilisateur tracé dans l'audit
 * @param admin         administrateur : seul à décider d'un code oublié (ADR 0041)
 */
public record DecideurConnexion(UUID prospecteurId, String identifiant, boolean admin) {

    public static DecideurConnexion gestion(String identifiant, boolean admin) {
        return new DecideurConnexion(null, identifiant, admin);
    }

    public static DecideurConnexion prospecteur(UUID prospecteurId, String identifiant) {
        return new DecideurConnexion(prospecteurId, identifiant, false);
    }
}
