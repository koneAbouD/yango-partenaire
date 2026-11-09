package ci.tmk.partenaire.chauffeur.web;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.chauffeur.ChauffeurService;
import ci.tmk.partenaire.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.chauffeur.FiltreChauffeurs;
import ci.tmk.partenaire.chauffeur.StatutChauffeur;
import ci.tmk.partenaire.commun.securite.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chauffeurs")
@Tag(name = "Chauffeurs")
class ChauffeurController {

    record ParametresCredit(@PositiveOrZero Long plafondPersonnalise, @NotNull Boolean retenueAutorisee) {
    }

    private final ChauffeurService chauffeurs;

    ChauffeurController(ChauffeurService chauffeurs) {
        this.chauffeurs = chauffeurs;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Liste filtrée des chauffeurs")
    List<FicheChauffeur> lister(@RequestParam(required = false) StatutChauffeur statut,
                                @RequestParam(required = false) String niveau,
                                @RequestParam(required = false) String workStatus,
                                @RequestParam(required = false) String q,
                                @RequestParam(defaultValue = "50") int limite,
                                @RequestParam(defaultValue = "0") int offset) {
        return chauffeurs.rechercher(new FiltreChauffeurs(statut, niveau, workStatus, q, limite, offset));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Fiche d'un chauffeur")
    FicheChauffeur lire(@PathVariable UUID id) {
        return chauffeurs.lire(id);
    }

    @PatchMapping("/{id}/credit")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Plafond personnalisé et autorisation de retenue sur le solde Yango")
    FicheChauffeur modifierCredit(@PathVariable UUID id, @Valid @RequestBody ParametresCredit corps) {
        return chauffeurs.modifierCredit(id, corps.plafondPersonnalise(), corps.retenueAutorisee(),
                UtilisateurCourant.identifiant());
    }
}
