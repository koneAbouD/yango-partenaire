package ci.tmk.partenaire.credit.web;

import java.util.List;

import ci.tmk.partenaire.credit.DetteEnRetard;
import ci.tmk.partenaire.credit.IndicateursCredit;
import ci.tmk.partenaire.credit.TableauDeBordCredit;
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
class PilotageController {

    private final IndicateursCredit indicateurs;

    PilotageController(IndicateursCredit indicateurs) {
        this.indicateurs = indicateurs;
    }

    @GetMapping("/dettes/en-retard")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Dettes en retard avec ancienneté")
    List<DetteEnRetard> enRetard(@RequestParam(defaultValue = "200") int limite) {
        return indicateurs.dettesEnRetard(Math.min(limite, 1000));
    }

    @GetMapping("/rapports/tableau-de-bord")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Indicateurs du recouvrement (section 4.6)")
    TableauDeBordCredit tableauDeBord() {
        return indicateurs.tableauDeBord();
    }
}
