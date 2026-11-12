package ci.tmk.partenaire.interfaces.rest.avance;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.usecases.credit.AnnulerAvanceUseCase;
import ci.tmk.partenaire.application.usecases.credit.DemanderAvanceUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetAvancesUseCase;
import ci.tmk.partenaire.application.usecases.credit.PasserEnContentieuxUseCase;
import ci.tmk.partenaire.application.usecases.credit.RefuserAvanceUseCase;
import ci.tmk.partenaire.application.usecases.credit.ValiderAvanceUseCase;
import ci.tmk.partenaire.interfaces.rest.avance.dto.request.DecisionValidationRequest;
import ci.tmk.partenaire.interfaces.rest.avance.dto.request.DemandeAvanceRequest;
import ci.tmk.partenaire.interfaces.rest.avance.dto.response.AvanceResponse;
import ci.tmk.partenaire.interfaces.rest.avance.mapper.AvanceRestMapper;
import ci.tmk.partenaire.interfaces.rest.common.ChauffeurConnecte;
import ci.tmk.partenaire.interfaces.rest.common.MotifRequest;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/avances")
@Tag(name = "Avances", description = "Demandes de recharge, validation, remise de dette")
class AvanceController {

    private final DemanderAvanceUseCase demander;
    private final ValiderAvanceUseCase valider;
    private final RefuserAvanceUseCase refuser;
    private final AnnulerAvanceUseCase annuler;
    private final PasserEnContentieuxUseCase contentieux;
    private final GetAvancesUseCase lecture;
    private final ChauffeurConnecte chauffeurConnecte;

    AvanceController(DemanderAvanceUseCase demander, ValiderAvanceUseCase valider, RefuserAvanceUseCase refuser,
                     AnnulerAvanceUseCase annuler, PasserEnContentieuxUseCase contentieux, GetAvancesUseCase lecture,
                     ChauffeurConnecte chauffeurConnecte) {
        this.demander = demander;
        this.valider = valider;
        this.refuser = refuser;
        this.annuler = annuler;
        this.contentieux = contentieux;
        this.lecture = lecture;
        this.chauffeurConnecte = chauffeurConnecte;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Demander une avance (le chauffeur pour lui-même, le gestionnaire pour un chauffeur)")
    AvanceResponse demander(@Valid @RequestBody DemandeAvanceRequest corps, Authentication auth,
                            @RequestHeader(name = "Idempotency-Key", required = false) String cle) {
        UUID chauffeurId;
        if (ChauffeurConnecte.estGestionnaire(auth)) {
            if (corps.chauffeurId() == null) {
                throw new ExceptionMetier("CHAUFFEUR_OBLIGATOIRE", "Le chauffeur est obligatoire");
            }
            chauffeurId = corps.chauffeurId();
        } else {
            chauffeurId = chauffeurConnecte.id();
        }
        return AvanceRestMapper.versReponse(
                demander.executer(chauffeurId, corps.montant(), UtilisateurCourant.identifiant(), cle));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Avances filtrées (file de validation : statut=DEMANDEE)")
    List<AvanceResponse> lister(@RequestParam(required = false) UUID chauffeurId,
                                @RequestParam(required = false) StatutAvance statut,
                                @RequestParam(defaultValue = "100") int limite) {
        return AvanceRestMapper.versReponses(lecture.rechercher(chauffeurId, statut, limite));
    }

    @GetMapping("/mes-avances")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    List<AvanceResponse> mesAvances(@RequestParam(defaultValue = "50") int limite) {
        return AvanceRestMapper.versReponses(lecture.rechercher(chauffeurConnecte.id(), null, limite));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    AvanceResponse lire(@PathVariable UUID id) {
        Avance avance = lecture.parId(id);
        chauffeurConnecte.verifierAcces(avance.chauffeurId());
        return AvanceRestMapper.versReponse(avance);
    }

    @PostMapping("/{id}/validation")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Valider (déclenche la recharge Yango) ou refuser une avance")
    AvanceResponse decider(@PathVariable UUID id, @Valid @RequestBody DecisionValidationRequest corps) {
        String par = UtilisateurCourant.identifiant();
        return AvanceRestMapper.versReponse(corps.decision() == DecisionValidationRequest.Decision.VALIDER
                ? valider.executer(id, par) : refuser.executer(id, corps.motif(), par));
    }

    @PostMapping("/{id}/annulation")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Remise de dette (double validation par deux administrateurs)")
    AvanceResponse annuler(@PathVariable UUID id, @Valid @RequestBody MotifRequest corps) {
        return AvanceRestMapper.versReponse(annuler.executer(id, corps.motif(), UtilisateurCourant.identifiant()));
    }

    @PostMapping("/{id}/contentieux")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Passer une dette en contentieux")
    AvanceResponse contentieux(@PathVariable UUID id, @Valid @RequestBody MotifRequest corps) {
        return AvanceRestMapper.versReponse(contentieux.executer(id, corps.motif(), UtilisateurCourant.identifiant()));
    }
}
