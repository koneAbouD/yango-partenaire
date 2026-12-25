package ci.tmk.partenaire.application.domain.chauffeur;

import java.util.UUID;

/** Chauffeur déjà connu lors d'une synchronisation : identifiant interne, dernier statut Yango et téléphone. */
public record ChauffeurExistant(UUID id, String workStatus, String telephone) {
}
