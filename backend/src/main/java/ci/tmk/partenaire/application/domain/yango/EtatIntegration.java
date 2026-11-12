package ci.tmk.partenaire.application.domain.yango;

import java.util.List;

/** État des synchronisations et opérations à examiner (écran « intégration Yango »). */
public record EtatIntegration(List<SyncEtat> flux, List<OperationYango> operationsAQuestionner) {
}
