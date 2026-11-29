package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;

/**
 * Un changement de véhicule de l'historique.
 *
 * @param origine {@code APPLICATION} (le chauffeur), {@code GESTION} (back-office) ou {@code YANGO} (Control room, vu à la synchronisation)
 */
public record ChangementVehiculeResponse(Instant date, String ancienneImmatriculation, String ancienLibelle,
                                         String nouvelleImmatriculation, String nouveauLibelle, String origine) {
}
