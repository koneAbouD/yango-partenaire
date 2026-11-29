package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.Instant;

/**
 * Un changement de véhicule du chauffeur, pour son historique.
 *
 * @param ancien  véhicule quitté ; {@code null} si le chauffeur n'en avait pas
 * @param nouveau véhicule pris ; {@code null} si Yango lui a retiré son véhicule sans en lier un autre
 */
public record ChangementVehicule(Instant date, Vehicule ancien, Vehicule nouveau, Origine origine) {

    /**
     * D'où vient le changement : l'application (le chauffeur ou son prospecteur), la gestion (back-office, ADR 0030)
     * ou Yango (Control room, vu à la synchronisation).
     */
    public enum Origine { APPLICATION, GESTION, YANGO }
}
