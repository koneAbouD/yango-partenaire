package ci.tmk.partenaire.application.exception;

/** Keycloak ou le canal d'envoi des codes ne répond pas (HTTP 503). */
public class ServiceAuthentificationIndisponibleException extends ExceptionMetier {

    public ServiceAuthentificationIndisponibleException(String message, Throwable cause) {
        super("SERVICE_AUTHENTIFICATION_INDISPONIBLE", message);
        initCause(cause);
    }
}
