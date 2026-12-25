package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Origine;

/**
 * Changement de numéro à traiter par un administrateur. L'ancien numéro est en clair, pour l'appeler ; le nouveau n'est pas
 * montré : le chauffeur doit le dicter. {@code dernierChangement} : {@code null} si le numéro n'a jamais été changé.
 */
public record ChangementNumeroATraiterResponse(UUID id, UUID chauffeurId, String nom, String ancienTelephone,
                                               Origine origine, boolean prospecteur, boolean enCours, Instant creeLe,
                                               Instant expireLe, int essaisRestants, Instant dernierChangement) {
}
