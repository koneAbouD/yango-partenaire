package ci.tmk.partenaire.interfaces.rest.connexion;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.DecideurConnexion;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.usecases.auth.ValiderConnexionUseCase;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.ConnexionAValiderResponse;
import ci.tmk.partenaire.interfaces.rest.auth.mapper.AuthRestMapper;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexions sur un nouveau téléphone, vues par la gestion (ADR 0017) : celles qui lui reviennent (chauffeurs sans
 * prospecteur, prospecteurs sans superviseur) et toutes les autres, qu'elle peut reprendre. Les codes oubliés ne sont
 * montrés qu'aux administrateurs (ADR 0041).
 */
@RestController
@RequestMapping("/api/v1/demandes-connexion")
@Tag(name = "Connexions à valider")
@PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'SUPERVISEUR')")
class ValidationConnexionController {

    private final ValiderConnexionUseCase validations;

    ValidationConnexionController(ValiderConnexionUseCase validations) {
        this.validations = validations;
    }

    @GetMapping
    @Operation(summary = "Connexions en attente de validation (les demandes adressées à la gestion d'abord)")
    List<ConnexionAValiderResponse> lister() {
        return validations.enAttente(decideur()).stream().map(AuthRestMapper::versReponse).toList();
    }

    @PostMapping("/{id}/acceptation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accepter(@PathVariable UUID id) {
        validations.decider(id, true, decideur());
    }

    @PostMapping("/{id}/refus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void refuser(@PathVariable UUID id) {
        validations.decider(id, false, decideur());
    }

    private static DecideurConnexion decideur() {
        return DecideurConnexion.gestion(UtilisateurCourant.identifiant(), UtilisateurCourant.aLeRole(Roles.ADMIN));
    }
}
