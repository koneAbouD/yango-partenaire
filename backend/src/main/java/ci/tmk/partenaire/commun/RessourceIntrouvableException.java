package ci.tmk.partenaire.commun;

public class RessourceIntrouvableException extends ExceptionMetier {

    public RessourceIntrouvableException(String ressource, Object id) {
        super("RESSOURCE_INTROUVABLE", ressource + " introuvable : " + id);
    }
}
