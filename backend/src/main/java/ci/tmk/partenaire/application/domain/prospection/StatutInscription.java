package ci.tmk.partenaire.application.domain.prospection;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import ci.tmk.partenaire.application.exception.ExceptionMetier;

/** Pipeline d'une inscription (section 6.2), transitions explicites. */
public enum StatutInscription {
    SOUMISE,
    VALIDEE,
    CREATION_EN_COURS,
    CREEE,
    REJETEE,
    REJETEE_DOUBLON,
    ECHEC_CREATION,
    FRAUDE;

    private static final Map<StatutInscription, Set<StatutInscription>> TRANSITIONS = Map.of(
            SOUMISE, EnumSet.of(VALIDEE, REJETEE, REJETEE_DOUBLON, FRAUDE),
            VALIDEE, EnumSet.of(CREATION_EN_COURS),
            CREATION_EN_COURS, EnumSet.of(CREEE, REJETEE_DOUBLON, ECHEC_CREATION),
            ECHEC_CREATION, EnumSet.of(CREATION_EN_COURS, CREEE, REJETEE, REJETEE_DOUBLON),
            CREEE, EnumSet.of(FRAUDE),
            REJETEE, EnumSet.noneOf(StatutInscription.class),
            REJETEE_DOUBLON, EnumSet.noneOf(StatutInscription.class),
            FRAUDE, EnumSet.noneOf(StatutInscription.class));

    public StatutInscription verifierTransition(StatutInscription cible) {
        if (!TRANSITIONS.get(this).contains(cible)) {
            throw new ExceptionMetier("TRANSITION_INTERDITE", "Transition interdite : " + this + " → " + cible);
        }
        return cible;
    }
}
