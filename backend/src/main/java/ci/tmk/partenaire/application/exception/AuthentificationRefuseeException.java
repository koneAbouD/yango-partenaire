package ci.tmk.partenaire.application.exception;

/** Identifiants, code OTP ou jeton de rafraîchissement refusés (HTTP 401). */
public class AuthentificationRefuseeException extends ExceptionMetier {

    public AuthentificationRefuseeException(String code, String message) {
        super(code, message);
    }

    /** Session ouverte sous un numéro que le compte n'a plus (ADR 0037). */
    public static AuthentificationRefuseeException numeroChange() {
        return new AuthentificationRefuseeException("NUMERO_CHANGE",
                "Votre numéro a été changé. Connectez-vous avec votre nouveau numéro.");
    }
}
