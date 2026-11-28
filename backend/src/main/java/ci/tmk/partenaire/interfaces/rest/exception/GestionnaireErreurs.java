package ci.tmk.partenaire.interfaces.rest.exception;

import java.net.URI;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.TropDeTentativesException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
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

    /** Champs refusés par la validation (ADR 0020) : chaque champ et la raison, en français. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
                                                                  HttpHeaders entetes, HttpStatusCode statut,
                                                                  WebRequest requete) {
        String champs = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + raison(f))
                .distinct()
                .collect(Collectors.joining(" ; "));
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Saisie invalide — " + champs);
        detail.setType(URI.create("urn:partenaire:erreur:SAISIE_INVALIDE"));
        detail.setTitle("SAISIE_INVALIDE");
        detail.setProperty("code", "SAISIE_INVALIDE");
        return ResponseEntity.badRequest().body(detail);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
                                                                  HttpHeaders entetes, HttpStatusCode statut,
                                                                  WebRequest requete) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Requête illisible : vérifiez le format des valeurs saisies.");
        detail.setType(URI.create("urn:partenaire:erreur:REQUETE_ILLISIBLE"));
        detail.setTitle("REQUETE_ILLISIBLE");
        detail.setProperty("code", "REQUETE_ILLISIBLE");
        return ResponseEntity.badRequest().body(detail);
    }

    /** Les messages des {@code @Pattern} sont écrits en français ; les autres contraintes ont un libellé fixe. */
    private static String raison(FieldError f) {
        String code = f.getCode() == null ? "" : f.getCode();
        return switch (code) {
            case "NotBlank", "NotNull", "NotEmpty" -> "obligatoire";
            case "Size" -> "longueur invalide";
            case "Pattern", "Email" -> f.getDefaultMessage() != null && !f.getDefaultMessage().startsWith("must")
                    ? f.getDefaultMessage() : "format invalide";
            case "Positive", "PositiveOrZero", "Min", "Max", "DecimalMin", "DecimalMax" -> "valeur hors limites";
            default -> "valeur invalide";
        };
    }

    private static ProblemDetail probleme(HttpStatus statut, ExceptionMetier e) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(statut, e.getMessage());
        detail.setType(URI.create("urn:partenaire:erreur:" + e.code()));
        detail.setTitle(e.code());
        detail.setProperty("code", e.code());
        return detail;
    }
}
