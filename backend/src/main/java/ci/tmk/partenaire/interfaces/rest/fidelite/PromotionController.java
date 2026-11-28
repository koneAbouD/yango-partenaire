package ci.tmk.partenaire.interfaces.rest.fidelite;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.usecases.fidelite.GererPromotionsUseCase;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.ActivationRequest;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.PromotionRequest;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.response.PromotionResponse;
import ci.tmk.partenaire.interfaces.rest.fidelite.mapper.FideliteRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/promotions")
@PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
@Tag(name = "Promotions")
class PromotionController {

    private final GererPromotionsUseCase promotions;

    PromotionController(GererPromotionsUseCase promotions) {
        this.promotions = promotions;
    }

    @GetMapping
    List<PromotionResponse> lister() {
        return promotions.lister().stream().map(FideliteRestMapper::versReponse).toList();
    }

    @GetMapping("/{id}")
    PromotionResponse lire(@PathVariable UUID id) {
        return FideliteRestMapper.versReponse(promotions.lire(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer une règle de promotion (définition validée par JSON Schema)")
    PromotionResponse creer(@Valid @RequestBody PromotionRequest corps) {
        return FideliteRestMapper.versReponse(promotions.creer(corps.code(), corps.libelle(),
                corps.definition().toString(), UtilisateurCourant.identifiant()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    PromotionResponse modifier(@PathVariable UUID id, @Valid @RequestBody PromotionRequest corps) {
        return FideliteRestMapper.versReponse(promotions.modifier(id, corps.libelle(), corps.definition().toString(),
                UtilisateurCourant.identifiant()));
    }

    @PatchMapping("/{id}/activation")
    @PreAuthorize("hasRole('ADMIN')")
    PromotionResponse activer(@PathVariable UUID id, @RequestBody ActivationRequest corps) {
        return FideliteRestMapper.versReponse(promotions.activer(id, corps.actif(), UtilisateurCourant.identifiant()));
    }
}
