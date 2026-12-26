package ci.tmk.partenaire.interfaces.rest.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Demande de connexion vue par son valideur (téléphone masqué).
 *
 * @param role {@code CHAUFFEUR} ou {@code PROSPECTEUR}
 * @param motif {@code NOUVEAU_TELEPHONE}, {@code ANCIEN_TELEPHONE} ou {@code CODE_OUBLIE}
 */
public record ConnexionAValiderResponse(UUID id, String nom, String telephone, String role, String appareil,
                                        Instant creeLe, Instant expireLe, String motif) {
}
