package ci.tmk.partenaire.application.domain.prospection;

import java.util.UUID;

/** Commission positive versée pour un chauffeur déclaré frauduleux, pas encore reprise. */
public record CommissionAReprendre(UUID commissionId, UUID chauffeurId, TypeCommission type, long montant, String mois) {
}
