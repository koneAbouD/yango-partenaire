package ci.tmk.partenaire.application.domain.auth;

/** Pourquoi une connexion par numéro attend une validation. */
public enum MotifDemandeConnexion {

    /** Téléphone jamais vu pour ce numéro (ADR 0017). */
    NOUVEAU_TELEPHONE,

    /** Code d'accès oublié ou bloqué : seul un administrateur décide (ADR 0041). */
    CODE_OUBLIE,

    /** Téléphone déjà utilisé puis remplacé par un autre : le back-office décide (ADR 0042). */
    ANCIEN_TELEPHONE
}
