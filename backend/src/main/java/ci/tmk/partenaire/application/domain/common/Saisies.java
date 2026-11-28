package ci.tmk.partenaire.application.domain.common;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Règles de saisie communes (ADR 0020) : ce qu'un champ texte a le droit de contenir. Les expressions sont des
 * constantes pour servir aussi dans les annotations {@code @Pattern} des requêtes REST.
 */
public final class Saisies {

    /** Nom ou prénom : lettres (accents compris), espaces, apostrophes, tirets et points ; 60 caractères au plus. */
    public static final String NOM_PERSONNE = "^\\p{L}(?:[\\p{L}' .-]{0,58}[\\p{L}.])?$";

    /** Nom d'organisation, libellé : lettres, chiffres et ponctuation courante ; 80 caractères au plus. */
    public static final String LIBELLE = "^[\\p{L}\\p{N}][\\p{L}\\p{N} '.,&()/+%-]{0,79}$";

    /** Marque ou modèle de véhicule : lettres, chiffres, espaces, points, apostrophes, tirets, plus. */
    public static final String MARQUE_MODELE = "^[\\p{L}\\p{N}][\\p{L}\\p{N} .'+-]{0,39}$";

    /** Numéro de permis ou de pièce : lettres, chiffres, espaces, points, barres et tirets ; 3 à 30 caractères. */
    public static final String NUMERO_DOCUMENT = "^[A-Za-z0-9][A-Za-z0-9 ./-]{2,29}$";

    /** Téléphone tel que saisi : chiffres, espaces, plus, points, tirets et parenthèses. */
    public static final String TELEPHONE = "^[+0-9 ().-]{8,20}$";

    /** Référence de paiement ou de saisie manuelle. */
    public static final String REFERENCE = "^[A-Za-z0-9][A-Za-z0-9 ._/:#-]{0,59}$";

    /** Code court (promotion, parrainage). */
    public static final String CODE = "^[A-Za-z0-9_-]{2,40}$";

    /** Texte libre (motif) : tout sauf les chevrons, qui n'ont rien à faire dans un motif affiché au back-office. */
    public static final String TEXTE_LIBRE = "^[^<>]*$";

    /** Identifiant technique (règle de travail Yango, appareil, jeton) : lettres, chiffres, tirets, soulignés. */
    public static final String IDENTIFIANT = "^[A-Za-z0-9_-]{1,100}$";

    private static final Pattern INVISIBLES = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Co}\\p{Cn}&&[^\\n]]");
    private static final Pattern ESPACES = Pattern.compile("[\\p{Z}\\t]+");

    private Saisies() {
    }

    /**
     * Nettoie une saisie : forme Unicode composée, caractères de contrôle et invisibles retirés (zéro-largeur,
     * inversion de sens d'écriture…), espaces répétés réduits à un seul, blancs de début et de fin ôtés.
     * Les retours à la ligne sont gardés (motifs sur plusieurs lignes).
     */
    public static String nettoyer(String saisie) {
        if (saisie == null) {
            return null;
        }
        String s = Normalizer.normalize(saisie, Normalizer.Form.NFC);
        s = INVISIBLES.matcher(s).replaceAll("");
        s = ESPACES.matcher(s).replaceAll(" ");
        return s.strip();
    }
}
