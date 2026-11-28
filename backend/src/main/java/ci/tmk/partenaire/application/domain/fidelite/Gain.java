package ci.tmk.partenaire.application.domain.fidelite;

/** Récompense calculée pour un chauffeur : montant en FCFA (versé sur le solde Yango) et/ou points. */
public record Gain(long montant, int points) {

    public boolean nul() {
        return montant <= 0 && points <= 0;
    }
}
