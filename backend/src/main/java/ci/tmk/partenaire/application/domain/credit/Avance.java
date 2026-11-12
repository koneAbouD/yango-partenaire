package ci.tmk.partenaire.application.domain.credit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Avance(
        UUID id,
        UUID chauffeurId,
        long montant,
        StatutAvance statut,
        String niveau,
        Instant dateEcheance,
        String demandeePar,
        Instant demandeeLe,
        String premiereValidationPar,
        String validePar,
        Instant valideLe,
        String motifRefus,
        UUID operationYangoId,
        String referenceYango,
        String motifEchec,
        Instant debutLe,
        Instant contentieuxLe,
        Instant contentieuxProposeLe,
        String annulationDemandeePar,
        String annulationMotif,
        List<Echeance> echeances) {

    public long resteDu() {
        return echeances.stream().filter(e -> e.statut() != StatutEcheance.ANNULEE).mapToLong(Echeance::restant).sum();
    }
}
