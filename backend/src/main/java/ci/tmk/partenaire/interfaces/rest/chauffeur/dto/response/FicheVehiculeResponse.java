package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.util.List;

/**
 * Fiche d'un véhicule du parc (ADR 0031).
 *
 * @param couleur      code de la liste fermée ({@code BLANC}…), {@code null} si inconnu
 * @param couleurYango libellé tel que Yango le donne, ou code de l'application
 * @param boite        {@code MANUELLE}, {@code AUTOMATIQUE}, {@code null} si Yango ne la donne pas
 * @param aJour        {@code false} : Yango injoignable, fiche tirée de la copie locale
 */
public record FicheVehiculeResponse(String yangoCarId, String immatriculation, String marque, String modele,
                                    Integer annee, String couleur, String couleurYango, String boite, String statut,
                                    String indicatif, List<String> conducteurs, boolean aJour) {
}
