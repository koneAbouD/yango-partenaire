package ci.tmk.partenaire.application.domain.comptabilite;

public enum Sens {
    DEBIT("D"),
    CREDIT("C");

    private final String code;

    Sens(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public Sens inverse() {
        return this == DEBIT ? CREDIT : DEBIT;
    }

    public static Sens depuisCode(String code) {
        return "D".equals(code) ? DEBIT : CREDIT;
    }
}
