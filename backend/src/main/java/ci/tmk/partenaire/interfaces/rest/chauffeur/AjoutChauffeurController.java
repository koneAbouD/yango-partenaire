package ci.tmk.partenaire.interfaces.rest.chauffeur;

import ci.tmk.partenaire.application.usecases.prospection.AjouterChauffeurUseCase;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.InscriptionRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.InscriptionResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.mapper.ProspectionRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Ajout d'un chauffeur depuis le back-office (ADR 0023). */
@RestController
@RequestMapping("/api/v1/chauffeurs")
@Tag(name = "Chauffeurs")
class AjoutChauffeurController {

    private final AjouterChauffeurUseCase ajout;

    AjoutChauffeurController(AjouterChauffeurUseCase ajout) {
        this.ajout = ajout;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Ajouter un chauffeur : dossier saisi et validé d'office, création chez Yango par l'outbox")
    InscriptionResponse ajouter(@Valid @RequestBody InscriptionRequest corps) {
        return ProspectionRestMapper.versReponse(
                ajout.executer(UtilisateurCourant.identifiant(), ProspectionRestMapper.versDomaine(corps)));
    }
}
