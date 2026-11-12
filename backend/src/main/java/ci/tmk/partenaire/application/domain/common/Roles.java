package ci.tmk.partenaire.application.domain.common;

/** Rôles Keycloak (realm « partenaire »). */
public final class Roles {

    public static final String ADMIN = "ADMIN";
    public static final String GESTIONNAIRE = "GESTIONNAIRE";
    public static final String CHAUFFEUR = "CHAUFFEUR";
    public static final String PROSPECTEUR = "PROSPECTEUR";
    public static final String SUPERVISEUR = "SUPERVISEUR";
    public static final String SYSTEME = "systeme";

    private Roles() {
    }
}
