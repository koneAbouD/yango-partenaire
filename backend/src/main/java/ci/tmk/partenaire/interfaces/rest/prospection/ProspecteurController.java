package ci.tmk.partenaire.interfaces.rest.prospection;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.DecideurConnexion;
import ci.tmk.partenaire.application.usecases.auth.ValiderConnexionUseCase;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.ConnexionAValiderResponse;
import ci.tmk.partenaire.interfaces.rest.auth.mapper.AuthRestMapper;
import ci.tmk.partenaire.application.usecases.prospection.GererProspecteursUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GererRelevesUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GetGainsProspecteurUseCase;
import ci.tmk.partenaire.interfaces.rest.common.ProspecteurConnecte;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.ProspecteurRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.GainsResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ProspecteurResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ReleveResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.mapper.ProspectionRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/prospecteurs")
@Tag(name = "Prospecteurs")
class ProspecteurController {

    private final GererProspecteursUseCase prospecteurs;
    private final GetGainsProspecteurUseCase gains;
    private final GererRelevesUseCase releves;
    private final ProspecteurConnecte prospecteurConnecte;
    private final ValiderConnexionUseCase validations;

    ProspecteurController(GererProspecteursUseCase prospecteurs, GetGainsProspecteurUseCase gains,
                          GererRelevesUseCase releves, ProspecteurConnecte prospecteurConnecte,
                          ValiderConnexionUseCase validations) {
        this.prospecteurs = prospecteurs;
        this.gains = gains;
        this.releves = releves;
        this.prospecteurConnecte = prospecteurConnecte;
        this.validations = validations;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer la fiche d'un prospecteur (son compte Keycloak porte le même téléphone)")
    ProspecteurResponse creer(@Valid @RequestBody ProspecteurRequest corps) {
        return ProspectionRestMapper.versReponse(prospecteurs.creer(corps.nom(), corps.telephone(), corps.type(),
                corps.superviseurId(), UtilisateurCourant.identifiant()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISEUR', 'GESTIONNAIRE')")
    List<ProspecteurResponse> lister() {
        return prospecteurs.lister().stream().map(ProspectionRestMapper::versReponse).toList();
    }

    @GetMapping("/me/gains")
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Gains, pipeline, palier du mois et relevés du prospecteur connecté")
    GainsResponse mesGains() {
        return ProspectionRestMapper.versReponse(gains.executer(prospecteurConnecte.id()));
    }

    @GetMapping("/me/releves")
    @PreAuthorize("hasRole('PROSPECTEUR')")
    List<ReleveResponse> mesReleves() {
        return releves.duProspecteur(prospecteurConnecte.id()).stream().map(ProspectionRestMapper::versReponse).toList();
    }

    @GetMapping("/me/demandes-connexion")
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Connexions sur un nouveau téléphone à valider par le prospecteur (ADR 0017)",
            description = "Chauffeurs qu'il a inscrits et prospecteurs qu'il supervise.")
    List<ConnexionAValiderResponse> demandesConnexion() {
        return validations.enAttente(decideur()).stream().map(AuthRestMapper::versReponse).toList();
    }

    @PostMapping("/me/demandes-connexion/{id}/acceptation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('PROSPECTEUR')")
    void accepterConnexion(@PathVariable UUID id) {
        validations.decider(id, true, decideur());
    }

    @PostMapping("/me/demandes-connexion/{id}/refus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('PROSPECTEUR')")
    void refuserConnexion(@PathVariable UUID id) {
        validations.decider(id, false, decideur());
    }

    private DecideurConnexion decideur() {
        return new DecideurConnexion(prospecteurConnecte.id(), UtilisateurCourant.identifiant());
    }
}
