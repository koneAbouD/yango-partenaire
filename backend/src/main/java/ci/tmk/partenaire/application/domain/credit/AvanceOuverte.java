package ci.tmk.partenaire.application.domain.credit;

import java.util.UUID;

/** Avance ouverte d'un chauffeur, pour un passage en contentieux groupé. */
public record AvanceOuverte(UUID avanceId, StatutAvance statut, String nomChauffeur) {
}
