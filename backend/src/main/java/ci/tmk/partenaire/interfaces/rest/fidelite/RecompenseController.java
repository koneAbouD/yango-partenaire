package ci.tmk.partenaire.interfaces.rest.fidelite;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.usecases.fidelite.GererRecompensesUseCase;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.DecisionRecompenseRequest;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.RecompenseResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.mapper.FideliteRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recompenses")
@PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
@Tag(name = "Récompenses")
class RecompenseController {

    private final GererRecompensesUseCase recompenses;

    RecompenseController(GererRecompensesUseCase recompenses) {
        this.recompenses = recompenses;
    }

    @GetMapping
    List<RecompenseResponse> rechercher(@RequestParam(required = false) StatutRecompense statut,
                                        @RequestParam(required = false) UUID chauffeurId) {
        return recompenses.rechercher(statut, chauffeurId).stream().map(FideliteRestMapper::versReponse).toList();
    }

    @PostMapping("/{id}/validation")
    @Operation(summary = "Valider (versement Yango planifié) ou refuser (motif obligatoire) une récompense")
    RecompenseResponse decider(@PathVariable UUID id, @RequestBody DecisionRecompenseRequest corps) {
        return FideliteRestMapper.versReponse(recompenses.decider(id, corps.accepter(), corps.motif(),
                UtilisateurCourant.identifiant()));
    }
}
