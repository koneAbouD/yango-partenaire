package ci.tmk.partenaire.interfaces.rest.fidelite;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.usecases.fidelite.EchangerPointsUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererNiveauxUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererParrainageUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GetFideliteChauffeurUseCase;
import ci.tmk.partenaire.interfaces.rest.common.ChauffeurConnecte;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.EchangePointsRequest;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.NiveauRequest;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.ParrainRequest;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.FideliteResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.NiveauResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.RecompenseResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.mapper.FideliteRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Fidélité")
class FideliteController {

    private final GetFideliteChauffeurUseCase fidelite;
    private final EchangerPointsUseCase echange;
    private final GererParrainageUseCase parrainage;
    private final GererNiveauxUseCase niveaux;
    private final ChauffeurConnecte chauffeurConnecte;

    FideliteController(GetFideliteChauffeurUseCase fidelite, EchangerPointsUseCase echange,
                       GererParrainageUseCase parrainage, GererNiveauxUseCase niveaux,
                       ChauffeurConnecte chauffeurConnecte) {
        this.fidelite = fidelite;
        this.echange = echange;
        this.parrainage = parrainage;
        this.niveaux = niveaux;
        this.chauffeurConnecte = chauffeurConnecte;
    }

    @GetMapping("/chauffeurs/moi/fidelite")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @Operation(summary = "Niveau, progression, points, promotions en cours et parrainage du chauffeur connecté")
    FideliteResponse maFidelite() {
        return FideliteRestMapper.versReponse(fidelite.executer(chauffeurConnecte.id()));
    }

    @PostMapping("/chauffeurs/moi/points/echange")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @Operation(summary = "Échanger des lots de points contre du crédit Yango")
    RecompenseResponse echanger(@Valid @RequestBody EchangePointsRequest corps) {
        return FideliteRestMapper.versReponse(echange.executer(chauffeurConnecte.id(), corps.lots()));
    }

    @GetMapping("/chauffeurs/{id}/fidelite")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    FideliteResponse fidelite(@PathVariable UUID id) {
        return FideliteRestMapper.versReponse(fidelite.executer(id));
    }

    @PatchMapping("/chauffeurs/{id}/parrain")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Rattacher un chauffeur à son parrain (code de parrainage)")
    FideliteResponse definirParrain(@PathVariable UUID id, @Valid @RequestBody ParrainRequest corps) {
        parrainage.definirParrain(id, corps.code(), UtilisateurCourant.identifiant());
        return FideliteRestMapper.versReponse(fidelite.executer(id));
    }

    @GetMapping("/niveaux")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    List<NiveauResponse> niveaux() {
        return niveaux.lister().stream().map(FideliteRestMapper::versReponse).toList();
    }

    @PutMapping("/niveaux/{code}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Modifier un niveau (seuils croissants, plafond, délai, règle de travail Yango)")
    NiveauResponse modifierNiveau(@PathVariable String code, @Valid @RequestBody NiveauRequest corps) {
        return FideliteRestMapper.versReponse(niveaux.modifier(FideliteRestMapper.versDomaine(code, corps),
                UtilisateurCourant.identifiant()));
    }
}
