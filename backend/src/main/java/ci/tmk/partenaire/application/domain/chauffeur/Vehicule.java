package ci.tmk.partenaire.application.domain.chauffeur;

/** Véhicule actuellement lié au chauffeur chez Yango (lecture seule, issu de la synchronisation). */
public record Vehicule(String yangoCarId, String immatriculation, String marque, String modele) {
}
