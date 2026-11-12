package ci.tmk.partenaire.application.domain.yango;

public enum StatutTransactionYango {
    IN_PROGRESS,
    SUCCESS,
    FAIL;

    public static StatutTransactionYango depuisApi(String valeur) {
        return switch (valeur) {
            case "in_progress" -> IN_PROGRESS;
            case "success" -> SUCCESS;
            case "fail" -> FAIL;
            default -> throw new IllegalArgumentException("Statut de transaction Yango inconnu : " + valeur);
        };
    }
}
