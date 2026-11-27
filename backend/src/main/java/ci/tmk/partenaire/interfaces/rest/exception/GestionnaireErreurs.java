package ci.tmk.partenaire.interfaces.rest.exception;

import java.net.URI;

import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.TropDeTentativesException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Erreurs au format RFC 7807 (application/problem+json), messages en français (section 9).
 */
@RestControllerAdvice
class GestionnaireErreurs extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RessourceIntrouvableException.class)
    ProblemDetail introuvable(RessourceIntrouvableException e) {
        return probleme(HttpStatus.NOT_FOUND, e);
    }

    @ExceptionHandler(AuthentificationRefuseeException.class)
    ProblemDetail authentification(AuthentificationRefuseeException e) {
        return probleme(HttpStatus.UNAUTHORIZED, e);
    }

    @ExceptionHandler(ServiceAuthentificationIndisponibleException.class)
    ProblemDetail authentificationIndisponible(ServiceAuthentificationIndisponibleException e) {
        return probleme(HttpStatus.SERVICE_UNAVAILABLE, e);
    }

    @ExceptionHandler(TropDeTentativesException.class)
    ProblemDetail tropDeTentatives(TropDeTentativesException e) {
        return probleme(HttpStatus.TOO_MANY_REQUESTS, e);
    }

    @ExceptionHandler(ExceptionMetier.class)
    ProblemDetail metier(ExceptionMetier e) {
        return probleme(HttpStatus.UNPROCESSABLE_ENTITY, e);
    }

    private static ProblemDetail probleme(HttpStatus statut, ExceptionMetier e) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(statut, e.getMessage());
        detail.setType(URI.create("urn:partenaire:erreur:" + e.code()));
        detail.setTitle(e.code());
        detail.setProperty("code", e.code());
        return detail;
    }
}
