package ci.tmk.partenaire.application.domain.yango;

import java.time.Year;
import java.util.Objects;
import java.util.Set;

import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.exception.ExceptionMetier;

/**
 * Modification d'un véhicule du parc depuis le back-office (ADR 0031). Un champ {@code null} reste inchangé.
 *
 * @param immatriculation plaque normalisée
 * @param statut          {@code park_profile.status} choisi parmi {@link #STATUTS}
 */
public record ModificationVehicule(String marque, String modele, Integer annee, CouleurVehicule couleur,
                                   String immatriculation, BoiteVitesses boite, String statut) {

    /** Statuts que la gestion peut donner : en service, hors service, au garage. */
    public static final Set<String> STATUTS = Set.of("working", "not_working", "repairing");

    /** Contrôle et normalise la saisie (mêmes règles que l'ajout, ADR 0020) ; chaînes vides = inchangé. */
    public static ModificationVehicule saisie(String marque, String modele, Integer annee, CouleurVehicule couleur,
                                              String immatriculation, BoiteVitesses boite, String statut,
                                              Year anneeCourante) {
        String m = vide(Saisies.nettoyer(marque));
        String mo = vide(Saisies.nettoyer(modele));
        if ((m != null && !m.matches(Saisies.MARQUE_MODELE)) || (mo != null && !mo.matches(Saisies.MARQUE_MODELE))) {
            throw new ExceptionMetier("VEHICULE_SAISIE_INVALIDE",
                    "Véhicule : marque et modèle en lettres et chiffres, 40 caractères au plus");
        }
        String plaque = null;
        if (vide(immatriculation) != null) {
            plaque = Immatriculations.valide(immatriculation);
            if (plaque == null) {
                throw new ExceptionMetier("PLAQUE_INVALIDE", Immatriculations.MESSAGE_FORMATS);
            }
        }
        if (annee != null && (annee < VehiculeACreer.ANNEE_MIN || annee > anneeCourante.getValue() + 1)) {
            throw new ExceptionMetier("VEHICULE_ANNEE_INVALIDE", "Année du véhicule invalide : " + annee);
        }
        String s = vide(statut);
        if (s != null && !STATUTS.contains(s)) {
            throw new ExceptionMetier("STATUT_VEHICULE_INVALIDE",
                    "Statut du véhicule : en service, hors service ou au garage");
        }
        return new ModificationVehicule(m, mo, annee, couleur, plaque, boite, s);
    }

    /** Ne garde que ce qui diffère de {@code actuel} : rien à envoyer à Yango si le résultat est {@link #vide()}. */
    public ModificationVehicule changementsPar(DetailVehiculeYango actuel) {
        return new ModificationVehicule(
                differe(marque, actuel.marque()), differe(modele, actuel.modele()), differe(annee, actuel.annee()),
                differe(couleur, actuel.couleur()),
                immatriculation == null || Immatriculations.correspondent(actuel.immatriculation(), immatriculation)
                        ? null : immatriculation,
                differe(boite, actuel.boite()), differe(statut, actuel.statut()));
    }

    public boolean vide() {
        return marque == null && modele == null && annee == null && couleur == null && immatriculation == null
                && boite == null && statut == null;
    }

    private static <T> T differe(T nouveau, T actuel) {
        return nouveau == null || Objects.equals(nouveau, actuel) ? null : nouveau;
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte;
    }
}
