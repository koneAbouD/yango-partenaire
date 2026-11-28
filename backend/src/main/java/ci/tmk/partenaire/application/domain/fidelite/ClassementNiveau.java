package ci.tmk.partenaire.application.domain.fidelite;

import java.util.Comparator;
import java.util.List;

/**
 * Classement mensuel (section 5.1 et 5.2) : le niveau est le plus élevé dont le seuil de courses terminées est
 * atteint ; un retard de remboursement dans le mois fait descendre d'un niveau, jamais sous le premier. Le
 * Platine (≥ 250 courses et 0 retard) en découle directement.
 */
public final class ClassementNiveau {

    private ClassementNiveau() {
    }

    public static ParametresNiveau classer(List<ParametresNiveau> niveaux, int coursesDuMois, boolean retardDansLeMois) {
        List<ParametresNiveau> ordonnes = niveaux.stream().sorted(Comparator.comparingInt(ParametresNiveau::ordre)).toList();
        int rang = 0;
        for (int i = 0; i < ordonnes.size(); i++) {
            if (coursesDuMois >= ordonnes.get(i).seuilCourses()) {
                rang = i;
            }
        }
        if (retardDansLeMois && rang > 0) {
            rang--;
        }
        return ordonnes.get(rang);
    }

    /** Niveau suivant dans l'ordre, ou {@code null} au sommet. */
    public static ParametresNiveau suivant(List<ParametresNiveau> niveaux, String code) {
        List<ParametresNiveau> ordonnes = niveaux.stream().sorted(Comparator.comparingInt(ParametresNiveau::ordre)).toList();
        for (int i = 0; i < ordonnes.size() - 1; i++) {
            if (ordonnes.get(i).code().equals(code)) {
                return ordonnes.get(i + 1);
            }
        }
        return null;
    }
}
