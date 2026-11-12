package ci.tmk.partenaire.application.domain.yango;

/** Valeurs de {@code data.kind} utilisées par l'application. */
public enum NatureTransaction {
    TOPUP("topup"),
    BONUS("bonus"),
    REFERAL("referal"),
    OTHER("other");

    private final String kind;

    NatureTransaction(String kind) {
        this.kind = kind;
    }

    public String kind() {
        return kind;
    }
}
