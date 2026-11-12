package ci.tmk.partenaire.interfaces.rest.yango.dto.response;

import java.util.List;

public record EtatIntegrationResponse(List<SyncEtatResponse> flux, List<OperationYangoResponse> operationsAQuestionner) {
}
