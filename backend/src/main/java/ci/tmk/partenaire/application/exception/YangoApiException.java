package ci.tmk.partenaire.application.exception;

/**
 * Erreur renvoyée par la Fleet API ou panne réseau ({@code statut = 0}).
 */
public class YangoApiException extends RuntimeException {

    private final int statut;
    private final String code;

    public YangoApiException(int statut, String code, String message) {
        super(message);
        this.statut = statut;
        this.code = code;
    }

    public YangoApiException(String message, Throwable cause) {
        super(message, cause);
        this.statut = 0;
        this.code = "INDISPONIBLE";
    }

    public int statut() {
        return statut;
    }

    public String code() {
        return code;
    }

    /** Panne réseau, 429 ou 5xx : l'opération peut être retentée (avec le même jeton d'idempotence). */
    public boolean transitoire() {
        return statut == 0 || statut == 429 || statut >= 500;
    }

    /** 403 : typiquement une clé sans le droit « transactions ». */
    public boolean droitsInsuffisants() {
        return statut == 403;
    }
}
