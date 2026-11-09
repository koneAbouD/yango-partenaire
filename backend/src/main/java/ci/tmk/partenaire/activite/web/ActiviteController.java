package ci.tmk.partenaire.activite.web;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.activite.ActiviteJour;
import ci.tmk.partenaire.activite.ActiviteService;
import ci.tmk.partenaire.chauffeur.ChauffeurConnecte;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chauffeurs")
@Tag(name = "Chauffeurs")
class ActiviteController {

    private final ActiviteService activite;
    private final ChauffeurConnecte chauffeurConnecte;

    ActiviteController(ActiviteService activite, ChauffeurConnecte chauffeurConnecte) {
        this.activite = activite;
        this.chauffeurConnecte = chauffeurConnecte;
    }

    @GetMapping("/{id}/activite")
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Activité journalière (courses terminées, annulations, revenu, marge partenaire)")
    List<ActiviteJour> activite(@PathVariable UUID id,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        chauffeurConnecte.verifierAcces(id);
        return activite.activite(id, du, au);
    }
}
