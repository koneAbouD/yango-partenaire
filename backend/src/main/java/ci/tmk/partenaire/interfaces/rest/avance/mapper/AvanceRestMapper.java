package ci.tmk.partenaire.interfaces.rest.avance.mapper;

import java.util.List;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.Echeance;
import ci.tmk.partenaire.interfaces.rest.avance.dto.response.AvanceResponse;
import ci.tmk.partenaire.interfaces.rest.avance.dto.response.EcheanceResponse;

public final class AvanceRestMapper {

    private AvanceRestMapper() {
    }

    public static AvanceResponse versReponse(Avance a) {
        return new AvanceResponse(a.id(), a.chauffeurId(), a.montant(), a.statut().name(), a.niveau(), a.dateEcheance(),
                a.demandeePar(), a.demandeeLe(), a.premiereValidationPar(), a.validePar(), a.valideLe(), a.motifRefus(),
                a.operationYangoId(), a.referenceYango(), a.motifEchec(), a.debutLe(), a.contentieuxLe(),
                a.contentieuxProposeLe(), a.annulationDemandeePar(), a.annulationMotif(), a.resteDu(),
                a.echeances().stream().map(AvanceRestMapper::versReponse).toList());
    }

    public static List<AvanceResponse> versReponses(List<Avance> avances) {
        return avances.stream().map(AvanceRestMapper::versReponse).toList();
    }

    static EcheanceResponse versReponse(Echeance e) {
        return new EcheanceResponse(e.id(), e.avanceId(), e.rang(), e.montant(), e.montantRembourse(),
                e.dateEcheance(), e.statut().name(), e.soldeeLe());
    }
}
