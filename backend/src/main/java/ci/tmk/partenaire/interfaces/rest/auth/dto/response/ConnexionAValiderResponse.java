package ci.tmk.partenaire.interfaces.rest.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Demande de connexion vue par son valideur (téléphone masqué).
 *
 * @param role {@code CHAUFFEUR} ou {@code PROSPECTEUR}
 */
public record ConnexionAValiderResponse(UUID id, String nom, String telephone, String role, String appareil,
                                        Instant creeLe, Instant expireLe) {
}
