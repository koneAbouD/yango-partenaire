package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import java.util.UUID;

import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.VehiculeRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Véhicule à ajouter au parc ; {@code chauffeurId} facultatif pour le lier aussitôt. */
public record AjoutVehiculeRequest(@NotNull @Valid VehiculeRequest vehicule, UUID chauffeurId) {
}
