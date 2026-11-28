package ci.tmk.partenaire.application.domain.prospection;

import java.time.Instant;
import java.util.UUID;

/**
 * Nouveau véhicule demandé par un prospecteur non autorisé à créer sans validation (ADR 0025) : la gestion
 * l'accepte (création chez Yango puis liaison au chauffeur) ou le refuse.
 *
 * @param chauffeurNom   et {@code prospecteurNom} : lus pour l'affichage, ignorés à l'enregistrement
 */
public record DemandeVehicule(UUID id, UUID prospecteurId, UUID inscriptionId, UUID chauffeurId,
                              VehiculeACreer vehicule, Statut statut, Instant creeLe, String decidePar,
                              Instant decideLe, String motif, String yangoCarId, String chauffeurNom,
                              String prospecteurNom) {

    public enum Statut { EN_ATTENTE, ACCEPTEE, REFUSEE }
}
