package ci.tmk.partenaire.application.domain.yango;

import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;

/**
 * Véhicule du parc tel que Yango le décrit ({@code GET /v2/parks/vehicles/car}, ADR 0031).
 *
 * @param couleur     couleur de la liste fermée, {@code null} si Yango en donne une inconnue
 * @param couleurYango libellé tel que Yango le donne (liste russe)
 * @param boite       {@code null} si Yango ne la renseigne pas
 * @param statut      {@code park_profile.status} : {@code working}, {@code not_working}, {@code repairing}…
 * @param indicatif   {@code park_profile.callsign}
 */
public record DetailVehiculeYango(String yangoCarId, String immatriculation, String marque, String modele,
                                  Integer annee, CouleurVehicule couleur, String couleurYango, BoiteVitesses boite,
                                  String statut, String indicatif) {

    /** Vue « copie du parc » de ce véhicule, pour la table {@code vehicule_parc}. */
    public VehiculeParcYango versParc() {
        return new VehiculeParcYango(yangoCarId, immatriculation, marque, modele, annee, couleurYango, statut);
    }

    /** Ce véhicule après la modification {@code m} (champs nuls inchangés). */
    public DetailVehiculeYango apres(ModificationVehicule m, String couleurYangoNouvelle) {
        return new DetailVehiculeYango(yangoCarId,
                m.immatriculation() == null ? immatriculation : m.immatriculation(),
                m.marque() == null ? marque : m.marque(),
                m.modele() == null ? modele : m.modele(),
                m.annee() == null ? annee : m.annee(),
                m.couleur() == null ? couleur : m.couleur(),
                m.couleur() == null ? couleurYango : couleurYangoNouvelle,
                m.boite() == null ? boite : m.boite(),
                m.statut() == null ? statut : m.statut(),
                indicatif);
    }
}
