package ci.tmk.partenaire.application.domain.prospection;

import java.util.UUID;

/**
 * @param moisReference mois de marge pour une commission récurrente
 * @param commissionReprise commission annulée par une ligne {@code REPRISE}
 */
public record LigneCommission(TypeCommission type, UUID chauffeurId, long montant, String moisReference,
                              UUID commissionReprise, String detail, int baremeVersion) {
}
