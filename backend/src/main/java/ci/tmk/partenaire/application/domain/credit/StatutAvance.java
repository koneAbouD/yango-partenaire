package ci.tmk.partenaire.application.domain.credit;

import ci.tmk.partenaire.application.exception.TransitionInterditeException;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Cycle de vie d'une avance (section 4.3) avec table explicite des transitions autorisées.
 */
public enum StatutAvance {
    DEMANDEE,
    VALIDEE,
    RECHARGE_EN_COURS,
    EN_COURS,
    PARTIELLEMENT_REMBOURSEE,
    SOLDEE,
    REFUSEE,
    ECHEC_RECHARGE,
    EN_RETARD,
    CONTENTIEUX,
    ANNULEE;

    private static final Map<StatutAvance, Set<StatutAvance>> TRANSITIONS = Map.ofEntries(
            Map.entry(DEMANDEE, EnumSet.of(VALIDEE, REFUSEE)),
            Map.entry(VALIDEE, EnumSet.of(RECHARGE_EN_COURS)),
            Map.entry(RECHARGE_EN_COURS, EnumSet.of(EN_COURS, ECHEC_RECHARGE)),
            Map.entry(EN_COURS, EnumSet.of(PARTIELLEMENT_REMBOURSEE, SOLDEE, EN_RETARD, CONTENTIEUX, ANNULEE)),
            Map.entry(PARTIELLEMENT_REMBOURSEE, EnumSet.of(SOLDEE, EN_RETARD, CONTENTIEUX, ANNULEE)),
            Map.entry(EN_RETARD, EnumSet.of(PARTIELLEMENT_REMBOURSEE, SOLDEE, CONTENTIEUX, ANNULEE)),
            Map.entry(CONTENTIEUX, EnumSet.of(SOLDEE, ANNULEE)),
            Map.entry(SOLDEE, EnumSet.noneOf(StatutAvance.class)),
            Map.entry(REFUSEE, EnumSet.noneOf(StatutAvance.class)),
            Map.entry(ECHEC_RECHARGE, EnumSet.noneOf(StatutAvance.class)),
            Map.entry(ANNULEE, EnumSet.noneOf(StatutAvance.class)));

    /** Statuts d'une dette ouverte (comptabilisée et non soldée). */
    public static final Set<StatutAvance> OUVERTS = EnumSet.of(EN_COURS, PARTIELLEMENT_REMBOURSEE, EN_RETARD, CONTENTIEUX);

    public boolean peutPasserA(StatutAvance cible) {
        return TRANSITIONS.get(this).contains(cible);
    }

    /** @throws TransitionInterditeException si la transition n'est pas dans la table */
    public StatutAvance verifierTransition(StatutAvance cible) {
        if (!peutPasserA(cible)) {
            throw new TransitionInterditeException(this, cible);
        }
        return cible;
    }
}
