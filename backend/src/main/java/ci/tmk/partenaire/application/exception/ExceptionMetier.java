package ci.tmk.partenaire.application.exception;

/**
 * Erreur de règle de gestion, restituée au client en RFC 7807 avec un code stable.
 */
public class ExceptionMetier extends RuntimeException {

    private final String code;

    public ExceptionMetier(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
