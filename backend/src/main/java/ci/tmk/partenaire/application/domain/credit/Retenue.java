package ci.tmk.partenaire.application.domain.credit;

import java.util.UUID;

/** Retenue sur le solde Yango ; statut {@code EN_COURS}, {@code SUCCES} ou {@code ECHEC}. */
public record Retenue(UUID id, UUID chauffeurId, long montant, String statut) {

    public boolean enCours() {
        return "EN_COURS".equals(statut);
    }
}
