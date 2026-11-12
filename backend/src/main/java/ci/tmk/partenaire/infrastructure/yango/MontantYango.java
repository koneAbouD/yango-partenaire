package ci.tmk.partenaire.infrastructure.yango;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Conversion des montants XOF entiers ↔ chaînes Yango ({@code ^-?[0-9]+(\.[0-9]{1,4})?$}).
 */
public final class MontantYango {

    private static final Logger LOG = LoggerFactory.getLogger(MontantYango.class);

    private MontantYango() {
    }

    public static String versYango(long montant) {
        return Long.toString(montant);
    }

    /** Aucune valeur refusée : une partie décimale non nulle est arrondie et journalisée. */
    public static Long depuisYango(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        BigDecimal decimal = new BigDecimal(valeur.trim());
        BigDecimal arrondi = decimal.setScale(0, RoundingMode.HALF_UP);
        if (decimal.compareTo(arrondi) != 0) {
            LOG.warn("Montant Yango non entier {} arrondi à {}", valeur, arrondi);
        }
        return arrondi.longValueExact();
    }

    public static long depuisYangoOuZero(String valeur) {
        Long montant = depuisYango(valeur);
        return montant == null ? 0L : montant;
    }
}
