package ci.tmk.partenaire.application.domain.yango;

public enum TypeOperationYango {
    TOPUP("avance"),
    RETENUE("retenue"),
    BONUS("bonus"),
    REFERAL("parrainage"),
    CREATION_PROFIL("inscription"),
    CHANGEMENT_REGLE("regle"),
    CREATION_VEHICULE("vehicule");

    private final String prefixeJeton;

    TypeOperationYango(String prefixeJeton) {
        this.prefixeJeton = prefixeJeton;
    }

    public String prefixeJeton() {
        return prefixeJeton;
    }
}
