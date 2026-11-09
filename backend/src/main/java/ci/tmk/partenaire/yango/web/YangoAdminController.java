package ci.tmk.partenaire.yango.web;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.commun.securite.UtilisateurCourant;
import ci.tmk.partenaire.yango.FluxSync;
import ci.tmk.partenaire.yango.OperationYango;
import ci.tmk.partenaire.yango.OperationYangoService;
import ci.tmk.partenaire.yango.RegleTravailYango;
import ci.tmk.partenaire.yango.SyncEtat;
import ci.tmk.partenaire.yango.SyncEtatService;
import ci.tmk.partenaire.yango.SynchronisationDemandee;
import ci.tmk.partenaire.yango.UsageCategorie;
import ci.tmk.partenaire.yango.internal.ReferentielYangoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/yango")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Intégration Yango", description = "État des synchronisations, opérations en échec, référentiels")
class YangoAdminController {

    record EtatIntegration(List<SyncEtat> flux, List<OperationYango> operationsAQuestionner) {
    }

    record ReferenceManuelle(@NotBlank String reference) {
    }

    record Motif(@NotBlank String motif) {
    }

    record Usage(@NotNull UsageCategorie usage) {
    }

    private static final int LIMITE_OPERATIONS = 200;

    private final SyncEtatService syncEtat;
    private final OperationYangoService operations;
    private final ReferentielYangoService referentiel;
    private final ApplicationEventPublisher evenements;

    YangoAdminController(SyncEtatService syncEtat, OperationYangoService operations,
                         ReferentielYangoService referentiel, ApplicationEventPublisher evenements) {
        this.syncEtat = syncEtat;
        this.operations = operations;
        this.referentiel = referentiel;
        this.evenements = evenements;
    }

    @GetMapping("/sync")
    @Operation(summary = "État des synchronisations et des opérations en échec")
    EtatIntegration etat() {
        return new EtatIntegration(syncEtat.tous(), operations.operationsAQuestionner(LIMITE_OPERATIONS));
    }

    @PostMapping("/sync/{flux}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Forcer une synchronisation (asynchrone)")
    void forcer(@PathVariable FluxSync flux, @RequestParam(defaultValue = "false") boolean complete) {
        evenements.publishEvent(new SynchronisationDemandee(flux, complete, UtilisateurCourant.identifiant()));
    }

    @PostMapping("/operations/{id}/relance")
    @Operation(summary = "Relancer une opération en échec (nouveau jeton d'idempotence)")
    OperationYango relancer(@PathVariable UUID id) {
        return operations.relancer(id, UtilisateurCourant.identifiant());
    }

    @PostMapping("/operations/{id}/saisie-manuelle")
    @Operation(summary = "Confirmer une opération saisie dans le Control room")
    OperationYango confirmer(@PathVariable UUID id, @Valid @RequestBody ReferenceManuelle corps) {
        return operations.confirmerSaisieManuelle(id, corps.reference(), UtilisateurCourant.identifiant());
    }

    @PostMapping("/operations/{id}/abandon")
    @Operation(summary = "Abandonner une opération en attente de saisie manuelle")
    OperationYango abandonner(@PathVariable UUID id, @Valid @RequestBody Motif corps) {
        return operations.abandonner(id, corps.motif(), UtilisateurCourant.identifiant());
    }

    @GetMapping("/regles-travail")
    @Operation(summary = "Règles de travail disponibles")
    List<RegleTravailYango> reglesTravail() {
        return referentiel.reglesTravail();
    }

    @GetMapping("/categories")
    @Operation(summary = "Catégories de transactions et leur usage")
    List<ReferentielYangoService.CategorieParametree> categories() {
        return referentiel.categories();
    }

    @PutMapping("/categories/{id}/usage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Définir l'usage d'une catégorie (ex. COMMISSION_PARC pour la marge partenaire)")
    void definirUsage(@PathVariable String id, @Valid @RequestBody Usage corps) {
        referentiel.definirUsage(id, corps.usage());
    }
}
