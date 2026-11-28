package ci.tmk.partenaire.application.domain.fidelite;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/** Évaluation pure d'une règle de promotion pour un chauffeur (section 5.3). */
public final class MoteurRegles {

    private MoteurRegles() {
    }

    /** Gain si le chauffeur est ciblé et remplit toutes les conditions ; vide sinon. */
    public static Optional<Gain> evaluer(RegleCampagne regle, MetriquesChauffeur m) {
        if (!regle.actif() || !regle.cible().concerne(m)
                || !regle.conditions().stream().allMatch(c -> c.verifiee(m))) {
            return Optional.empty();
        }
        RegleCampagne.Recompense r = regle.recompense();
        Gain gain = switch (r.type()) {
            case MONTANT -> new Gain(r.valeur().setScale(0, RoundingMode.HALF_UP).longValue(), 0);
            case POURCENTAGE -> new Gain(r.valeur().multiply(m.valeur(r.base() == null ? Metrique.MONTANT_REMBOURSE : r.base()))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).longValue(), 0);
            case POINTS -> new Gain(0, r.valeur().setScale(0, RoundingMode.HALF_UP).intValue());
        };
        if (regle.plafondParChauffeur() != null && gain.montant() > regle.plafondParChauffeur()) {
            gain = new Gain(regle.plafondParChauffeur(), gain.points());
        }
        return gain.nul() ? Optional.empty() : Optional.of(gain);
    }
}
