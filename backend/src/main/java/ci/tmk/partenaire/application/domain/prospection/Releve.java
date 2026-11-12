package ci.tmk.partenaire.application.domain.prospection;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Relevé mensuel d'un prospecteur ; statut {@code CALCULE}, {@code VALIDE} ou {@code PAYE}. */
public record Releve(UUID id, UUID prospecteurId, String mois, long total, String statut, String validePar,
                     String canalPaiement, String reference, Instant payeLe, Instant calculeLe,
                     List<Commission> lignes) {

    public record Commission(UUID id, UUID chauffeurId, TypeCommission type, long montant, String moisReference,
                             int baremeVersion, String detail) {
    }
}
