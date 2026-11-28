package ci.tmk.partenaire.application.domain.yango;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plaques d'immatriculation ivoiriennes : comparées et enregistrées sans espaces, tirets ni casse
 * ({@code AB-123-AB-01} → {@code AB123AB01}). Formats admis (ADR 0020) : le format actuel {@code AB-123-AB-01},
 * la plaque provisoire {@code 123456 WW CI 01} et l'ancien format {@code 1234 AB 01}, encore en circulation.
 */
public final class Immatriculations {

    public static final String MESSAGE_FORMATS =
            "Plaque invalide. Formats acceptés : AB-123-AB-01, 123456 WW CI 01 ou 1234 AB 01.";

    /** Suites de lettres ou de chiffres d'une plaque normalisée. */
    private static final Pattern GROUPES = Pattern.compile("[A-Z]+|\\d+");

    /** Format actuel : deux lettres, trois chiffres, deux lettres, deux chiffres. */
    private static final Pattern ACTUEL = Pattern.compile("^([A-Z]{2})(\\d{3})([A-Z]{2})(\\d{2})$");

    /** Plaque provisoire (WW) : quatre à six chiffres, WW, deux lettres, deux chiffres. */
    private static final Pattern PROVISOIRE = Pattern.compile("^(\\d{4,6})(WW)([A-Z]{2})(\\d{2})$");

    /** Ancien format : quatre chiffres, deux lettres, deux chiffres. */
    private static final Pattern ANCIEN = Pattern.compile("^(\\d{4})([A-Z]{2})(\\d{2})$");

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

    /** Plaque normalisée si elle suit un format ivoirien admis, sinon {@code null}. */
    public static String valide(String plaque) {
        String n = normaliser(plaque);
        if (n == null) {
            return null;
        }
        return ACTUEL.matcher(n).matches() || PROVISOIRE.matcher(n).matches() || ANCIEN.matcher(n).matches()
                ? n : null;
    }

    /**
     * Écritures à essayer dans la recherche texte de Yango, qui compare les caractères tels quels : la saisie, la
     * plaque normalisée, ses groupes séparés par des tirets puis par des espaces ({@code AB-123-AB-01},
     * {@code AB 123 AB 01}), et enfin le plus long groupe de chiffres ({@code 123}), qui retrouve la plaque quelle
     * que soit sa ponctuation chez Yango. Les résultats sont toujours filtrés par {@link #correspondent}.
     */
    public static List<String> variantesRecherche(String saisie) {
        String n = normaliser(saisie);
        if (n == null) {
            return List.of();
        }
        Set<String> variantes = new LinkedHashSet<>();
        variantes.add(saisie.strip().toUpperCase(Locale.ROOT));
        variantes.add(n);
        List<String> groupes = groupes(n);
        if (groupes.size() > 1) {
            variantes.add(String.join("-", groupes));
            variantes.add(String.join(" ", groupes));
        }
        groupes.stream().filter(g -> g.chars().allMatch(Character::isDigit))
                .max(Comparator.comparingInt(String::length))
                .filter(g -> g.length() >= 3)
                .ifPresent(variantes::add);
        return List.copyOf(variantes);
    }

    /** Groupes d'une plaque : ceux de son format s'il est reconnu, sinon ses suites de lettres et de chiffres. */
    private static List<String> groupes(String normalisee) {
        for (Pattern format : List.of(ACTUEL, PROVISOIRE, ANCIEN)) {
            Matcher m = format.matcher(normalisee);
            if (m.matches()) {
                List<String> groupes = new ArrayList<>();
                for (int i = 1; i <= m.groupCount(); i++) {
                    groupes.add(m.group(i));
                }
                return groupes;
            }
        }
        List<String> groupes = new ArrayList<>();
        Matcher m = GROUPES.matcher(normalisee);
        while (m.find()) {
            groupes.add(m.group());
        }
        return groupes;
    }

    public static boolean correspondent(String a, String b) {
        String na = normaliser(a);
        return na != null && na.equals(normaliser(b));
    }
}
