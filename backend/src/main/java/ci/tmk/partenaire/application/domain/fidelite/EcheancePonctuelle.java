package ci.tmk.partenaire.application.domain.fidelite;

import java.util.UUID;

/** Échéance soldée au plus tard à sa date : elle rapporte des points. */
public record EcheancePonctuelle(UUID echeanceId, UUID chauffeurId) {
}
