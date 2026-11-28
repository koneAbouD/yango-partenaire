package ci.tmk.partenaire.application.exception;

/** Identifiants, code OTP ou jeton de rafraîchissement refusés (HTTP 401). */
public class AuthentificationRefuseeException extends ExceptionMetier {

    public AuthentificationRefuseeException(String code, String message) {
        super(code, message);
    }
}
