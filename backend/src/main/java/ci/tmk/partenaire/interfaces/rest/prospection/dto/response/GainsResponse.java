package ci.tmk.partenaire.interfaces.rest.prospection.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record GainsResponse(long inscrits, long enValidation, long crees, long actives, long retenus,
                            int activationsDuMois, BigDecimal majorationPalier, Integer prochainPalierA,
                            long estimationDuMois, List<ReleveResponse> releves, List<Progression> pipeline) {

    public record Progression(InscriptionResponse inscription, int coursesFenetreActivation, int seuilActivation,
                              int coursesFenetreRetention, int seuilRetention, boolean active, boolean retenu) {
    }
}
