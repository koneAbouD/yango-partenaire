package ci.tmk.partenaire.application.domain.prospection;

public enum TypeCommission {
    ACTIVATION,
    RETENTION,
    RECURRENTE,
    BONUS_PALIER,
    /** Reprise (clawback) d'une commission versée pour un chauffeur déclaré frauduleux : montant négatif. */
    REPRISE
}
