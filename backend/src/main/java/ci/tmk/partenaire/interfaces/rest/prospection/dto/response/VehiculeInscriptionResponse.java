package ci.tmk.partenaire.interfaces.rest.prospection.dto.response;

/**
 * Véhicule du dossier ; {@code yangoCarId} une fois créé dans le parc, {@code erreur} si Yango l'a refusé.
 */
public record VehiculeInscriptionResponse(String marque, String modele, int annee, String couleur,
                                          String immatriculation, String boite, String yangoCarId, String erreur) {
}
