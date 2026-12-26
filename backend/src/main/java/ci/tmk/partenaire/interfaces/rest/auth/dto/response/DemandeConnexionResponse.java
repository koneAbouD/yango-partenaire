package ci.tmk.partenaire.interfaces.rest.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Connexion en attente de validation (HTTP 202) : nouveau téléphone (ADR 0017) ou code oublié (ADR 0041).
 *
 * @param jetonSuivi remis à la création seulement : le téléphone le présente pour suivre la demande
 * @param valideur   {@code PROSPECTEUR} (son prospecteur ou superviseur) ou {@code GESTION}
 * @param nomValideur nom du prospecteur valideur ; {@code null} pour la gestion
 * @param motif      {@code NOUVEAU_TELEPHONE}, {@code ANCIEN_TELEPHONE} ou {@code CODE_OUBLIE} (validé par un administrateur)
 */
public record DemandeConnexionResponse(UUID demandeId, String jetonSuivi, String valideur, String nomValideur,
                                       Instant expireLe, String motif) {
}
