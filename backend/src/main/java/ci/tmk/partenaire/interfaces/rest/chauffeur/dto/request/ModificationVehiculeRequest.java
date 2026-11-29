package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Modification d'un véhicule du parc (ADR 0031) : un champ absent ou vide reste inchangé.
 *
 * @param statut {@code working} (en service), {@code not_working} (hors service) ou {@code repairing} (au garage)
 */
public record ModificationVehiculeRequest(
        @Size(max = 40) @Pattern(regexp = "^$|" + Saisies.MARQUE_MODELE, message = "lettres et chiffres") String marque,
        @Size(max = 40) @Pattern(regexp = "^$|" + Saisies.MARQUE_MODELE, message = "lettres et chiffres") String modele,
        Integer annee, CouleurVehicule couleur,
        @Size(max = 20) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String immatriculation,
        BoiteVitesses boite,
        @Size(max = 20) @Pattern(regexp = "^$|working|not_working|repairing", message = "working, not_working ou repairing") String statut) {
}
