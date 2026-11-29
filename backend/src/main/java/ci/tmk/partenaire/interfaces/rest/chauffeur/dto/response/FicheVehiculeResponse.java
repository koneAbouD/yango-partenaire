package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Fiche d'un véhicule du parc (ADR 0031).
 *
 * @param couleur      code de la liste fermée ({@code BLANC}…), {@code null} si inconnu
 * @param couleurYango libellé tel que Yango le donne, ou code de l'application
 * @param boite        {@code MANUELLE}, {@code AUTOMATIQUE}, {@code null} si Yango ne la donne pas
 * @param conducteurs  noms des chauffeurs liés (repris dans {@code chauffeurs})
 * @param historique   prises et départs du véhicule, du plus récent au plus ancien
 * @param aJour        {@code false} : Yango injoignable, fiche tirée de la copie locale
 */
public record FicheVehiculeResponse(String yangoCarId, String immatriculation, String marque, String modele,
                                    Integer annee, String couleur, String couleurYango, String boite, String statut,
                                    String indicatif, List<String> conducteurs, List<ChauffeurLie> chauffeurs,
                                    List<Affectation> historique, boolean aJour) {

    /** @param telephone masqué */
    public record ChauffeurLie(UUID id, String nom, String telephone, String statut) {
    }

    /** @param evenement {@code PRIS} ou {@code QUITTE} ; @param origine {@code APPLICATION}, {@code GESTION}, {@code YANGO} */
    public record Affectation(Instant date, UUID chauffeurId, String chauffeur, String evenement, String origine) {
    }
}
