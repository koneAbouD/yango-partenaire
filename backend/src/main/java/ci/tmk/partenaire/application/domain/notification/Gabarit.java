package ci.tmk.partenaire.application.domain.notification;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Gabarit de message paramétrable ; variables {@code {montant}}, {@code {date}}… */
public record Gabarit(String titre, String texte) {

    private static final Pattern VARIABLE = Pattern.compile("\\{([a-zA-Z]+)}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH'h'mm", Locale.FRANCE)
            .withZone(ZoneId.of("Africa/Abidjan"));

    /** Remplace {@code {variable}} ; montants au format « 5 000 », dates en heure d'Abidjan. */
    public static String rendre(String gabarit, Map<String, Object> variables) {
        Matcher m = VARIABLE.matcher(gabarit);
        StringBuilder sortie = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sortie, Matcher.quoteReplacement(formater(variables.get(m.group(1)))));
        }
        m.appendTail(sortie);
        return sortie.toString();
    }

    private static String formater(Object valeur) {
        if (valeur == null) {
            return "";
        }
        if (valeur instanceof Long || valeur instanceof Integer) {
            return NumberFormat.getIntegerInstance(Locale.FRANCE).format(valeur)
                    .replace(' ', ' ').replace(' ', ' ');
        }
        if (valeur instanceof Instant || valeur instanceof TemporalAccessor) {
            return DATE.format((TemporalAccessor) valeur);
        }
        return valeur.toString();
    }
}
