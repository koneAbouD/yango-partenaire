package ci.tmk.partenaire.application.domain.prospection;

import java.time.Year;

import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.domain.yango.Immatriculations;
import ci.tmk.partenaire.application.exception.ExceptionMetier;

/**
 * Véhicule apporté par le chauffeur et saisi dans son dossier (étape facultative, ADR 0019) : créé dans le parc
 * Yango puis lié au chauffeur, une fois son profil créé.
 *
 * @param immatriculation plaque normalisée (sans espaces ni tirets, en majuscules)
 */
public record VehiculeACreer(String marque, String modele, int annee, CouleurVehicule couleur,
                             String immatriculation, BoiteVitesses boite) {

    /** Plus ancien millésime accepté. */
    public static final int ANNEE_MIN = 1990;

    /** Contrôle et normalise la saisie ; {@code anneeCourante} borne le millésime (l'année suivante est admise). */
    public static VehiculeACreer saisi(String marque, String modele, Integer annee, CouleurVehicule couleur,
                                       String immatriculation, BoiteVitesses boite, Year anneeCourante) {
        String m = Saisies.nettoyer(marque);
        String mo = Saisies.nettoyer(modele);
        if (blanc(m) || blanc(mo) || annee == null || couleur == null || blanc(immatriculation) || boite == null) {
            throw new ExceptionMetier("VEHICULE_INCOMPLET",
                    "Véhicule : marque, modèle, année, couleur, plaque et boîte de vitesses sont obligatoires");
        }
        if (!m.matches(Saisies.MARQUE_MODELE) || !mo.matches(Saisies.MARQUE_MODELE)) {
            throw new ExceptionMetier("VEHICULE_SAISIE_INVALIDE",
                    "Véhicule : marque et modèle en lettres et chiffres, 40 caractères au plus");
        }
        String plaque = Immatriculations.valide(immatriculation);
        if (plaque == null) {
            throw new ExceptionMetier("PLAQUE_INVALIDE", Immatriculations.MESSAGE_FORMATS);
        }
        if (annee < ANNEE_MIN || annee > anneeCourante.getValue() + 1) {
            throw new ExceptionMetier("VEHICULE_ANNEE_INVALIDE", "Année du véhicule invalide : " + annee);
        }
        return new VehiculeACreer(m, mo, annee, couleur, plaque, boite);
    }

    public String libelle() {
        return marque + " " + modele;
    }

    private static boolean blanc(String texte) {
        return texte == null || texte.isBlank();
    }
}
