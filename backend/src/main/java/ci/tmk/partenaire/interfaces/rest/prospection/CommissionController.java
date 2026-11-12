package ci.tmk.partenaire.interfaces.rest.prospection;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.usecases.prospection.CalculerCommissionsUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GererRelevesUseCase;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.PaiementReleveRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ReleveResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.mapper.ProspectionRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/commissions")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Commissions des prospecteurs")
class CommissionController {

    private final CalculerCommissionsUseCase calcul;
    private final GererRelevesUseCase releves;

    CommissionController(CalculerCommissionsUseCase calcul, GererRelevesUseCase releves) {
        this.calcul = calcul;
        this.releves = releves;
    }

    @PostMapping("/calcul")
    @Operation(summary = "Calculer (ou recalculer) les relevés d'un mois, ex. mois=2026-11")
    List<ReleveResponse> calculer(@RequestParam YearMonth mois) {
        return calcul.executer(mois).stream().map(ProspectionRestMapper::versReponse).toList();
    }

    @GetMapping("/releves")
    List<ReleveResponse> releves(@RequestParam YearMonth mois) {
        return releves.duMois(mois.toString()).stream().map(ProspectionRestMapper::versReponse).toList();
    }

    @PostMapping("/releves/{id}/validation")
    ReleveResponse valider(@PathVariable UUID id) {
        return ProspectionRestMapper.versReponse(releves.valider(id, UtilisateurCourant.identifiant()));
    }

    @PostMapping("/releves/{id}/paiement")
    @Operation(summary = "Enregistrer le paiement d'un relevé validé (écriture 622-PROSPECTION)")
    ReleveResponse payer(@PathVariable UUID id, @Valid @RequestBody PaiementReleveRequest corps) {
        return ProspectionRestMapper.versReponse(releves.payer(id, corps.canal(), corps.reference(),
                UtilisateurCourant.identifiant()));
    }
}
