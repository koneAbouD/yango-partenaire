package ci.tmk.partenaire.application.domain.yango;

import java.util.Locale;

/** Comparaison des plaques saisies et de celles de Yango : sans espaces, tirets ni casse. */
public final class Immatriculations {

    private Immatriculations() {
    }

    /** {@code "1234 ab-01"} → {@code "1234AB01"} ; {@code null} si rien d'exploitable. */
    public static String normaliser(String plaque) {
        if (plaque == null) {
            return null;
        }
        String n = plaque.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return n.isEmpty() ? null : n;
    }

    public static boolean correspondent(String a, String b) {
        String na = normaliser(a);
        return na != null && na.equals(normaliser(b));
    }
}
