package ci.tmk.partenaire.interfaces.rest.avance.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** @param chauffeurId obligatoire pour un gestionnaire, ignoré pour un chauffeur (lui-même) */
public record DemandeAvanceRequest(UUID chauffeurId, @NotNull @Positive @Max(10_000_000) Long montant) {
}
