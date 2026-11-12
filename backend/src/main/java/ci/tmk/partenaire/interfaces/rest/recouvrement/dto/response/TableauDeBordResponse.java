package ci.tmk.partenaire.interfaces.rest.recouvrement.dto.response;

import java.util.List;
import java.util.UUID;

public record TableauDeBordResponse(long encoursTotal, long encoursRetard1a3, long encoursRetard4a15,
                                    long encoursRetard16a30, long encoursRetardPlus30, Double tauxRecouvrement7j,
                                    Double tauxRecouvrement30j, Double partRetenueAutomatique30j,
                                    Double delaiMoyenRemboursementHeures, List<Debiteur> topDebiteurs,
                                    List<EncoursGestionnaire> encoursParGestionnaire, long rechargesEnEchec30j,
                                    long avancesAValider) {

    public record Debiteur(UUID chauffeurId, String nom, long encours) {
    }

    public record EncoursGestionnaire(String gestionnaire, long encours) {
    }
}
