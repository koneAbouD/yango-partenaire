package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;

import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Statut;

/** Dernière demande de changement de numéro, vue par le chauffeur ; {@code motif} : celui d'un refus. */
public record ChangementNumeroResponse(Statut statut, String nouveauTelephoneMasque, Instant creeLe, Instant expireLe,
                                       String motif) {
}
