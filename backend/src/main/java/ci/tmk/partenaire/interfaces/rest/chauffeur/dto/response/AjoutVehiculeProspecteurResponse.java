package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.util.UUID;

/** Véhicule ajouté et lié, ou demande envoyée à la gestion ({@code enAttente}, ADR 0025). */
public record AjoutVehiculeProspecteurResponse(String immatriculation, String marque, String modele,
                                               boolean enAttente, UUID demandeId) {
}
