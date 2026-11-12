package ci.tmk.partenaire.application.exception;

public class RessourceIntrouvableException extends ExceptionMetier {

    public RessourceIntrouvableException(String ressource, Object id) {
        super("RESSOURCE_INTROUVABLE", ressource + " introuvable : " + id);
    }
}
