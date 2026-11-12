package ci.tmk.partenaire.interfaces.rest.yango.mapper;

import ci.tmk.partenaire.application.domain.yango.CategorieParametree;
import ci.tmk.partenaire.application.domain.yango.EtatIntegration;
import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.RegleTravailYango;
import ci.tmk.partenaire.application.domain.yango.SyncEtat;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.CategorieResponse;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.EtatIntegrationResponse;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.OperationYangoResponse;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.RegleTravailResponse;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.SyncEtatResponse;

public final class YangoRestMapper {

    private YangoRestMapper() {
    }

    public static OperationYangoResponse versReponse(OperationYango o) {
        return new OperationYangoResponse(o.id(), o.type().name(), o.chauffeurId(), o.yangoDriverId(), o.montant(),
                o.idempotencyToken(), o.refInterne(), o.yangoId(), o.version(), o.statut().name(), o.tentatives(),
                o.relances(), o.verifications(), o.prochaineActionLe(), o.alerteEmise(), o.derniereErreur(),
                o.referenceManuelle(), o.creeLe(), o.creePar());
    }

    public static SyncEtatResponse versReponse(SyncEtat s) {
        return new SyncEtatResponse(s.flux().name(), s.fenetreDebut(), s.fenetreFin(), s.dernierSucces(),
                s.derniereErreur(), s.derniereErreurLe());
    }

    public static EtatIntegrationResponse versReponse(EtatIntegration e) {
        return new EtatIntegrationResponse(e.flux().stream().map(YangoRestMapper::versReponse).toList(),
                e.operationsAQuestionner().stream().map(YangoRestMapper::versReponse).toList());
    }

    public static RegleTravailResponse versReponse(RegleTravailYango r) {
        return new RegleTravailResponse(r.id(), r.nom(), r.actif());
    }

    public static CategorieResponse versReponse(CategorieParametree c) {
        return new CategorieResponse(c.id(), c.nom(), c.groupe(), c.actif(), c.usage().name());
    }
}
