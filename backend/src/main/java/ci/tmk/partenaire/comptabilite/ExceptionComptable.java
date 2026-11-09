package ci.tmk.partenaire.comptabilite;

import ci.tmk.partenaire.commun.ExceptionMetier;

public class ExceptionComptable extends ExceptionMetier {

    public ExceptionComptable(String message) {
        super("ERREUR_COMPTABLE", message);
    }
}
