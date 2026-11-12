package ci.tmk.partenaire.application.domain.chauffeur;

import java.util.UUID;

/** Chauffeur déjà connu lors d'une synchronisation : identifiant interne et dernier statut Yango. */
public record ChauffeurExistant(UUID id, String workStatus) {
}
