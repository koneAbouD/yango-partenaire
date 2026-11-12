package ci.tmk.partenaire.interfaces.rest.yango;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.SynchronisationDemandee;
import ci.tmk.partenaire.application.ports.event.EvenementPublisher;
import ci.tmk.partenaire.application.usecases.yango.GererOperationYangoUseCase;
import ci.tmk.partenaire.application.usecases.yango.GetEtatIntegrationUseCase;
import ci.tmk.partenaire.application.usecases.yango.ReferentielYangoUseCase;
import ci.tmk.partenaire.interfaces.rest.common.MotifRequest;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.yango.dto.request.ReferenceManuelleRequest;
import ci.tmk.partenaire.interfaces.rest.yango.dto.request.UsageCategorieRequest;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.CategorieResponse;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.EtatIntegrationResponse;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.OperationYangoResponse;
import ci.tmk.partenaire.interfaces.rest.yango.dto.response.RegleTravailResponse;
import ci.tmk.partenaire.interfaces.rest.yango.mapper.YangoRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

    private static final int LIMITE_OPERATIONS = 200;

    private final GetEtatIntegrationUseCase etat;
    private final GererOperationYangoUseCase operations;
    private final ReferentielYangoUseCase referentiel;
    private final EvenementPublisher evenements;

    YangoAdminController(GetEtatIntegrationUseCase etat, GererOperationYangoUseCase operations,
                         ReferentielYangoUseCase referentiel, EvenementPublisher evenements) {
        this.etat = etat;
        this.operations = operations;
        this.referentiel = referentiel;
        this.evenements = evenements;
    }

    @GetMapping("/sync")
    @Operation(summary = "État des synchronisations et des opérations en échec")
    EtatIntegrationResponse etat() {
        return YangoRestMapper.versReponse(etat.executer(LIMITE_OPERATIONS));
    }

    @PostMapping("/sync/{flux}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Forcer une synchronisation (asynchrone)")
    void forcer(@PathVariable FluxSync flux, @RequestParam(defaultValue = "false") boolean complete) {
        evenements.publier(new SynchronisationDemandee(flux, complete, UtilisateurCourant.identifiant()));
    }

    @PostMapping("/operations/{id}/relance")
    @Operation(summary = "Relancer une opération en échec (nouveau jeton d'idempotence)")
    OperationYangoResponse relancer(@PathVariable UUID id) {
        return YangoRestMapper.versReponse(operations.relancer(id, UtilisateurCourant.identifiant()));
    }

    @PostMapping("/operations/{id}/saisie-manuelle")
    @Operation(summary = "Confirmer une opération saisie dans le Control room")
    OperationYangoResponse confirmer(@PathVariable UUID id, @Valid @RequestBody ReferenceManuelleRequest corps) {
        return YangoRestMapper.versReponse(
                operations.confirmerSaisieManuelle(id, corps.reference(), UtilisateurCourant.identifiant()));
    }

    @PostMapping("/operations/{id}/abandon")
    @Operation(summary = "Abandonner une opération en attente de saisie manuelle")
    OperationYangoResponse abandonner(@PathVariable UUID id, @Valid @RequestBody MotifRequest corps) {
        return YangoRestMapper.versReponse(operations.abandonner(id, corps.motif(), UtilisateurCourant.identifiant()));
    }

    @GetMapping("/regles-travail")
    @Operation(summary = "Règles de travail disponibles")
    List<RegleTravailResponse> reglesTravail() {
        return referentiel.reglesTravail().stream().map(YangoRestMapper::versReponse).toList();
    }

    @GetMapping("/categories")
    @Operation(summary = "Catégories de transactions et leur usage")
    List<CategorieResponse> categories() {
        return referentiel.categories().stream().map(YangoRestMapper::versReponse).toList();
    }

    @PutMapping("/categories/{id}/usage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Définir l'usage d'une catégorie (ex. COMMISSION_PARC pour la marge partenaire)")
    void definirUsage(@PathVariable String id, @Valid @RequestBody UsageCategorieRequest corps) {
        referentiel.definirUsage(id, corps.usage());
    }
}
