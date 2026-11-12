package ci.tmk.partenaire.interfaces.rest.remboursement;

import ci.tmk.partenaire.application.usecases.credit.RembourserEnEspecesUseCase;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.RemboursementResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.mapper.ChauffeurRestMapper;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.remboursement.dto.request.RemboursementEspecesRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/remboursements")
@Tag(name = "Remboursements")
class RemboursementController {

    private final RembourserEnEspecesUseCase rembourser;

    RemboursementController(RembourserEnEspecesUseCase rembourser) {
        this.rembourser = rembourser;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Encaisser un remboursement en espèces (imputation FIFO)")
    RemboursementResponse encaisser(@Valid @RequestBody RemboursementEspecesRequest corps,
                                    @RequestHeader(name = "Idempotency-Key", required = false) String cle) {
        return ChauffeurRestMapper.versReponse(rembourser.executer(corps.chauffeurId(), corps.montant(),
                corps.reference(), UtilisateurCourant.identifiant(), cle));
    }
}
