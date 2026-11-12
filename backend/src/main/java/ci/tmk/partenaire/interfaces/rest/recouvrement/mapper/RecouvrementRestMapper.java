package ci.tmk.partenaire.interfaces.rest.recouvrement.mapper;

import ci.tmk.partenaire.application.domain.credit.DetteEnRetard;
import ci.tmk.partenaire.application.domain.credit.TableauDeBordCredit;
import ci.tmk.partenaire.interfaces.rest.recouvrement.dto.response.DetteEnRetardResponse;
import ci.tmk.partenaire.interfaces.rest.recouvrement.dto.response.TableauDeBordResponse;

public final class RecouvrementRestMapper {

    private RecouvrementRestMapper() {
    }

    public static DetteEnRetardResponse versReponse(DetteEnRetard d) {
        return new DetteEnRetardResponse(d.avanceId(), d.chauffeurId(), d.nom(), d.telephone(), d.statut().name(),
                d.restant(), d.plusAncienneEcheance(), d.joursRetard(), d.contentieuxPropose());
    }

    public static TableauDeBordResponse versReponse(TableauDeBordCredit t) {
        return new TableauDeBordResponse(t.encoursTotal(), t.encoursRetard1a3(), t.encoursRetard4a15(),
                t.encoursRetard16a30(), t.encoursRetardPlus30(), t.tauxRecouvrement7j(), t.tauxRecouvrement30j(),
                t.partRetenueAutomatique30j(), t.delaiMoyenRemboursementHeures(),
                t.topDebiteurs().stream()
                        .map(d -> new TableauDeBordResponse.Debiteur(d.chauffeurId(), d.nom(), d.encours())).toList(),
                t.encoursParGestionnaire().stream()
                        .map(e -> new TableauDeBordResponse.EncoursGestionnaire(e.gestionnaire(), e.encours())).toList(),
                t.rechargesEnEchec30j(), t.avancesAValider());
    }
}
