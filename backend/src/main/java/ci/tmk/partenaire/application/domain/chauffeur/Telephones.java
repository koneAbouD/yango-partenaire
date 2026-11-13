package ci.tmk.partenaire.application.domain.chauffeur;

public final class Telephones {

    private Telephones() {
    }

    /** Conserve les chiffres et le « + » ; {@code null} si rien d'exploitable. */
    public static String normaliser(String telephone) {
        if (telephone == null) {
            return null;
        }
        String chiffres = telephone.replaceAll("[^0-9+]", "");
        return chiffres.isEmpty() ? null : chiffres;
    }

    /**
     * Numéro ivoirien au format international {@code +225XXXXXXXXXX} (10 chiffres locaux) ; {@code null} si
     * invalide. Accepte espaces, tirets, préfixes {@code 00225} et {@code +225}.
     */
    public static String normaliserIvoirien(String telephone) {
        String chiffres = normaliser(telephone);
        if (chiffres == null) {
            return null;
        }
        if (chiffres.startsWith("00")) {
            chiffres = "+" + chiffres.substring(2);
        }
        if (chiffres.matches("[0-9]{10}")) {
            chiffres = "+225" + chiffres;
        }
        if (chiffres.matches("225[0-9]{10}")) {
            // Nom d'utilisateur Keycloak au format VTC Manager (indicatif sans « + »).
            chiffres = "+" + chiffres;
        }
        return chiffres.matches("\\+225[0-9]{10}") ? chiffres : null;
    }

    /**
     * Nom d'utilisateur Keycloak d'un numéro, au format de VTC Manager dont le realm est partagé (ADR 0013) :
     * {@code +2250701020304} → {@code 2250701020304}.
     */
    public static String identifiantKeycloak(String telephoneNormalise) {
        return telephoneNormalise.startsWith("+") ? telephoneNormalise.substring(1) : telephoneNormalise;
    }

    /** {@code ••••••••••0304} */
    public static String masquer(String telephone) {
        return telephone == null || telephone.length() < 4 ? ""
                : "•".repeat(telephone.length() - 4) + telephone.substring(telephone.length() - 4);
    }
}
