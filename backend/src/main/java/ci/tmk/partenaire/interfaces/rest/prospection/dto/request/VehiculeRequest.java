package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.CouleurVehicule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Véhicule apporté par le chauffeur (étape facultative du dossier, ADR 0019). */
public record VehiculeRequest(@NotBlank @Size(max = 40) @Pattern(regexp = Saisies.MARQUE_MODELE, message = "lettres et chiffres") String marque,
                              @NotBlank @Size(max = 40) @Pattern(regexp = Saisies.MARQUE_MODELE, message = "lettres et chiffres") String modele,
                              @NotNull Integer annee, @NotNull CouleurVehicule couleur,
                              @NotBlank @Size(max = 20) @Pattern(regexp = Saisies.TEXTE_LIBRE, message = "sans chevrons < >") String immatriculation, @NotNull BoiteVitesses boite) {
}
