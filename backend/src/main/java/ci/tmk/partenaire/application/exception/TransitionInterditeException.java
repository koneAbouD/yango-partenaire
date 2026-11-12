package ci.tmk.partenaire.application.exception;

import ci.tmk.partenaire.application.domain.credit.StatutAvance;

import ci.tmk.partenaire.application.exception.ExceptionMetier;

public class TransitionInterditeException extends ExceptionMetier {

    public TransitionInterditeException(StatutAvance depuis, StatutAvance vers) {
        super("TRANSITION_INTERDITE", "Transition interdite : " + depuis + " → " + vers);
    }
}
