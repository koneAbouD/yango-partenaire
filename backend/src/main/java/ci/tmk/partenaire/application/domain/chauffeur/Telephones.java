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
}
