package ci.tmk.partenaire.application.domain.credit;

import java.time.Instant;
import java.util.UUID;

/** Échéance ouverte proche ou passée, avec ce qu'il faut pour relancer le chauffeur. */
public record EcheanceSuivie(UUID echeanceId, UUID avanceId, UUID chauffeurId, String nom, String telephone,
                             boolean retenue, long restant, Instant date, StatutAvance statutAvance) {
}
