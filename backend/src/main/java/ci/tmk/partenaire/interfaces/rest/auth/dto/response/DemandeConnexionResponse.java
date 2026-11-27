package ci.tmk.partenaire.interfaces.rest.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Connexion en attente de validation sur ce nouveau téléphone (HTTP 202, ADR 0017).
 *
 * @param jetonSuivi remis à la création seulement : le téléphone le présente pour suivre la demande
 * @param valideur   {@code PROSPECTEUR} (son prospecteur ou superviseur) ou {@code GESTION}
 * @param nomValideur nom du prospecteur valideur ; {@code null} pour la gestion
 */
public record DemandeConnexionResponse(UUID demandeId, String jetonSuivi, String valideur, String nomValideur,
                                       Instant expireLe) {
}
