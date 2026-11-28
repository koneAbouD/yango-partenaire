package ci.tmk.partenaire.interfaces.rest.fidelite.mapper;

import java.time.Duration;

import ci.tmk.partenaire.application.domain.fidelite.FideliteChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne;
import ci.tmk.partenaire.application.services.RecompenseService;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.NiveauRequest;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.FideliteResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.NiveauResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.PromotionResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.RecompenseResponse;

public final class FideliteRestMapper {

    private FideliteRestMapper() {
    }

    public static PromotionResponse versReponse(RegleCampagne r) {
        return new PromotionResponse(r.id(), r.code(), r.libelle(), r.actif(), r.budgetMax(), r.budgetConsomme(),
                r.definition());
    }

    public static RecompenseResponse versReponse(Recompense r) {
        return new RecompenseResponse(r.id(), r.chauffeurId(), r.regleId(), r.type().name(), r.periode(),
                r.periodeDebut(), r.periodeFin(), r.montant(), r.points(), r.statut().name(),
                RecompenseService.libelle(r), r.filleulId(), r.operationYangoId(), r.validePar(), r.motif(),
                r.creeLe(), r.verseeLe());
    }

    public static NiveauResponse versReponse(ParametresNiveau n) {
        return new NiveauResponse(n.code(), n.ordre(), n.libelle(), n.seuilCourses(), n.plafondCredit(),
                n.delai().toHours(), n.nombreVersements(), n.validationAuto(), n.multiplicateurPoints(),
                n.workRuleId());
    }

    public static ParametresNiveau versDomaine(String code, NiveauRequest r) {
        return new ParametresNiveau(code, 0, r.libelle().trim(), r.seuilCourses(), r.plafondCredit(),
                Duration.ofHours(r.delaiHeures()), r.nombreVersements(), r.validationAuto(), r.multiplicateurPoints(),
                r.workRuleId());
    }

    public static FideliteResponse versReponse(FideliteChauffeur f) {
        return new FideliteResponse(f.niveau(), f.niveauSuivant(), f.seuilNiveauSuivant(), f.coursesDuMois(),
                f.points(), f.pointsParEchange(), f.valeurEchange(),
                f.promotions().stream().map(p -> new FideliteResponse.PromotionEnCoursResponse(p.code(), p.libelle(),
                        p.recurrence(), p.metrique(), p.progression(), p.objectif(), p.recompense(), p.typeGain()))
                        .toList(),
                f.recompenses().stream().map(FideliteRestMapper::versReponse).toList(), f.codeParrainage(),
                f.filleuls());
    }
}
