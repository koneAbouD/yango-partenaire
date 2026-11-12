package ci.tmk.partenaire.application.exception;

import ci.tmk.partenaire.application.exception.ExceptionMetier;

public class ExceptionComptable extends ExceptionMetier {

    public ExceptionComptable(String message) {
        super("ERREUR_COMPTABLE", message);
    }
}
