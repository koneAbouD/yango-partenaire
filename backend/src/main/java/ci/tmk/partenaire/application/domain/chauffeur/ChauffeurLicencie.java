package ci.tmk.partenaire.application.domain.chauffeur;

import java.util.UUID;

/**
 * Publié quand un chauffeur passe en {@code work_status = fired} : le module crédit examine ses dettes
 * (passage en contentieux, section 3.5).
 */
public record ChauffeurLicencie(UUID chauffeurId, String yangoDriverId) {
}
