package ci.tmk.partenaire.application.domain.comptabilite;

import java.util.Objects;

public record LigneEcriture(String compte, Sens sens, long montant) {

    public LigneEcriture {
        Objects.requireNonNull(compte, "compte");
        Objects.requireNonNull(sens, "sens");
        if (montant <= 0) {
            throw new IllegalArgumentException("Montant d'écriture strictement positif attendu : " + montant);
        }
    }

    public static LigneEcriture debit(String compte, long montant) {
        return new LigneEcriture(compte, Sens.DEBIT, montant);
    }

    public static LigneEcriture credit(String compte, long montant) {
        return new LigneEcriture(compte, Sens.CREDIT, montant);
    }
}
