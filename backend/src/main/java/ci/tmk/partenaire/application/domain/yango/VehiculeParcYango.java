package ci.tmk.partenaire.application.domain.yango;

/**
 * Véhicule du parc ({@code POST /v1/parks/cars/list}).
 *
 * @param statut {@code working}, {@code not_working}, {@code repairing}, {@code no_driver}, {@code pending},
 *               {@code unknown}
 */
public record VehiculeParcYango(String yangoCarId, String immatriculation, String marque, String modele,
                                Integer annee, String couleur, String statut) {
}
