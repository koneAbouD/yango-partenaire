package ci.tmk.partenaire.interfaces.rest.avance.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AvanceResponse(UUID id, UUID chauffeurId, long montant, String statut, String niveau,
                             Instant dateEcheance, String demandeePar, Instant demandeeLe,
                             String premiereValidationPar, String validePar, Instant valideLe, String motifRefus,
                             UUID operationYangoId, String referenceYango, String motifEchec, Instant debutLe,
                             Instant contentieuxLe, Instant contentieuxProposeLe, String annulationDemandeePar,
                             String annulationMotif, long resteDu, List<EcheanceResponse> echeances) {
}
