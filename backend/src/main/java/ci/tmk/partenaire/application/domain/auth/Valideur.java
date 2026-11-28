package ci.tmk.partenaire.application.domain.auth;

import java.util.UUID;

/**
 * Qui valide une connexion sur un nouveau téléphone (ADR 0017) : le prospecteur qui a inscrit le chauffeur, le
 * superviseur d'un prospecteur, sinon la gestion (back-office).
 *
 * @param prospecteurId prospecteur valideur ; {@code null} pour la gestion
 * @param nom           nom du prospecteur valideur, affiché au demandeur ; {@code null} pour la gestion
 */
public record Valideur(Type type, UUID prospecteurId, String nom) {

    public enum Type { PROSPECTEUR, GESTION }

    public static final Valideur GESTION = new Valideur(Type.GESTION, null, null);

    public static Valideur prospecteur(UUID id, String nom) {
        return new Valideur(Type.PROSPECTEUR, id, nom);
    }
}
