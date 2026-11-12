package ci.tmk.partenaire.application.domain.comptabilite;

import ci.tmk.partenaire.application.exception.ExceptionComptable;

import java.util.List;
import java.util.Objects;

/**
 * Ensemble équilibré d'écritures pour une opération métier, identifiée par ({@code typeOperation},
 * {@code refOperation}) : une même opération ne peut être comptabilisée qu'une fois.
 */
public record PieceComptable(String typeOperation, String refOperation, String libelle, String creePar,
                             List<LigneEcriture> lignes) {

    public PieceComptable {
        Objects.requireNonNull(typeOperation, "typeOperation");
        Objects.requireNonNull(refOperation, "refOperation");
        Objects.requireNonNull(creePar, "creePar");
        lignes = List.copyOf(lignes);
        if (lignes.size() < 2) {
            throw new ExceptionComptable("Une pièce comptable compte au moins deux lignes");
        }
        long debits = lignes.stream().filter(l -> l.sens() == Sens.DEBIT).mapToLong(LigneEcriture::montant).sum();
        long credits = lignes.stream().filter(l -> l.sens() == Sens.CREDIT).mapToLong(LigneEcriture::montant).sum();
        if (debits != credits) {
            throw new ExceptionComptable("Pièce déséquilibrée : débits " + debits + " ≠ crédits " + credits);
        }
    }
}
