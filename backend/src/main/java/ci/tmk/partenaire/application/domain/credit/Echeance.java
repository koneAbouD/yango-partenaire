package ci.tmk.partenaire.application.domain.credit;

import java.time.Instant;
import java.util.UUID;

public record Echeance(UUID id, UUID avanceId, int rang, long montant, long montantRembourse, Instant dateEcheance,
                       StatutEcheance statut, Instant soldeeLe) {

    public long restant() {
        return montant - montantRembourse;
    }
}
