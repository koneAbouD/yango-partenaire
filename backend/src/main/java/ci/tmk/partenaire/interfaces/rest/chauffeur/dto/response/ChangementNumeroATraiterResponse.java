package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Origine;

/**
 * Changement de numéro à traiter par la gestion. L'ancien numéro est en clair, pour l'appeler ; le nouveau n'est pas
 * montré : le chauffeur doit le dicter. {@code secondePersonneRequise} : l'utilisateur connecté a créé la demande, un
 * autre doit l'accepter.
 */
public record ChangementNumeroATraiterResponse(UUID id, UUID chauffeurId, String nom, String ancienTelephone,
                                               Origine origine, boolean prospecteur, boolean enCours, Instant creeLe,
                                               Instant expireLe, int essaisRestants,
                                               boolean secondePersonneRequise) {
}
