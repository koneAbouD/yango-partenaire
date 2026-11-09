package ci.tmk.partenaire.credit;

import ci.tmk.partenaire.commun.ExceptionMetier;

public class TransitionInterditeException extends ExceptionMetier {

    public TransitionInterditeException(StatutAvance depuis, StatutAvance vers) {
        super("TRANSITION_INTERDITE", "Transition interdite : " + depuis + " → " + vers);
    }
}
