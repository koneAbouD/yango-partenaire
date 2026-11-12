package ci.tmk.partenaire.interfaces.rest.recouvrement;

import java.util.List;

import ci.tmk.partenaire.application.usecases.credit.GetIndicateursCreditUseCase;
import ci.tmk.partenaire.interfaces.rest.recouvrement.dto.response.DetteEnRetardResponse;
import ci.tmk.partenaire.interfaces.rest.recouvrement.dto.response.TableauDeBordResponse;
import ci.tmk.partenaire.interfaces.rest.recouvrement.mapper.RecouvrementRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Recouvrement et pilotage")
class RecouvrementController {

    private final GetIndicateursCreditUseCase indicateurs;

    RecouvrementController(GetIndicateursCreditUseCase indicateurs) {
        this.indicateurs = indicateurs;
    }

    @GetMapping("/dettes/en-retard")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Dettes en retard avec ancienneté")
    List<DetteEnRetardResponse> enRetard(@RequestParam(defaultValue = "200") int limite) {
        return indicateurs.dettesEnRetard(limite).stream().map(RecouvrementRestMapper::versReponse).toList();
    }

    @GetMapping("/rapports/tableau-de-bord")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Indicateurs du recouvrement (section 4.6)")
    TableauDeBordResponse tableauDeBord() {
        return RecouvrementRestMapper.versReponse(indicateurs.tableauDeBord());
    }
}
