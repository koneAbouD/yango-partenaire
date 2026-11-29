package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Demande de nouveau véhicule d'un prospecteur (ADR 0025). */
public record DemandeVehiculeResponse(UUID id, UUID inscriptionId, String immatriculation, String marque, String modele, int annee,
                                      String couleur, String boite, String statut, String motif, String chauffeur,
                                      String prospecteur, Instant creeLe,
                                      Instant decideLe) {
}
