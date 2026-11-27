package ci.tmk.partenaire.application.exception;

/** Plafond de tentatives atteint (HTTP 429). */
public class TropDeTentativesException extends ExceptionMetier {

    public TropDeTentativesException(String message) {
        super("TROP_DE_TENTATIVES", message);
    }
}
