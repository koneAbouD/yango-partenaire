package ci.tmk.partenaire.application.domain.auth;

/** Vie d'une demande de connexion sur un nouveau téléphone. */
public enum StatutDemandeConnexion {
    EN_ATTENTE,
    ACCEPTEE,
    REFUSEE,
    EXPIREE,
    /** Acceptée puis récupérée par le téléphone demandeur : elle ne sert qu'une fois. */
    UTILISEE
}
