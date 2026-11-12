package ci.tmk.partenaire.application.domain.yango;

/**
 * Solde du chauffeur chez Yango et part bloquée (bonus, sans espèces, pourboires…), base du calcul de retenue.
 */
public record SoldeYango(long solde, long soldeBloque) {

    public long disponible() {
        return solde - soldeBloque;
    }
}
