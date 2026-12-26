package ci.tmk.partenaire.interfaces.rest.prospection;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.DecideurConnexion;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.prospection.ProfilChauffeurApporte;
import ci.tmk.partenaire.application.domain.prospection.ResultatAjoutVehicule;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.usecases.auth.ValiderConnexionUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ModifierChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.prospection.ChauffeursDuProspecteurUseCase;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.ConnexionAValiderResponse;
import ci.tmk.partenaire.interfaces.rest.auth.mapper.AuthRestMapper;
import ci.tmk.partenaire.application.usecases.prospection.GererProspecteursUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GererRelevesUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GetGainsProspecteurUseCase;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ChangementVehiculeRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ModificationChauffeurRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.AjoutVehiculeProspecteurResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.VehiculeResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.mapper.DemandeVehiculeRestMapper;
import ci.tmk.partenaire.interfaces.rest.common.ProspecteurConnecte;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.fidelite.dto.request.ActivationRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.ProspecteurRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.VehiculeRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.GainsResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ProfilChauffeurApporteResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ProspecteurResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.ReleveResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.mapper.ProspectionRestMapper;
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
@RequestMapping("/api/v1/prospecteurs")
@Tag(name = "Prospecteurs")
class ProspecteurController {

    private final GererProspecteursUseCase prospecteurs;
    private final GetGainsProspecteurUseCase gains;
    private final GererRelevesUseCase releves;
    private final ProspecteurConnecte prospecteurConnecte;
    private final ValiderConnexionUseCase validations;
    private final ChauffeursDuProspecteurUseCase mesChauffeurs;
    private final ModifierChauffeurUseCase modification;

    ProspecteurController(GererProspecteursUseCase prospecteurs, GetGainsProspecteurUseCase gains,
                          GererRelevesUseCase releves, ProspecteurConnecte prospecteurConnecte,
                          ValiderConnexionUseCase validations, ChauffeursDuProspecteurUseCase mesChauffeurs,
                          ModifierChauffeurUseCase modification) {
        this.prospecteurs = prospecteurs;
        this.gains = gains;
        this.releves = releves;
        this.prospecteurConnecte = prospecteurConnecte;
        this.validations = validations;
        this.mesChauffeurs = mesChauffeurs;
        this.modification = modification;
    }

    @GetMapping("/me/chauffeurs/{inscriptionId}")
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Profil d'un chauffeur inscrit par le prospecteur connecté (téléphone masqué)")
    ProfilChauffeurApporteResponse profilChauffeur(@PathVariable UUID inscriptionId) {
        return versReponse(mesChauffeurs.profil(prospecteurConnecte.id(), inscriptionId));
    }

    @PatchMapping("/me/chauffeurs/{inscriptionId}")
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Corriger l'identité d'un chauffeur inscrit, jusqu'au délai qui suit sa création chez Yango (ADR 0026)")
    ProfilChauffeurApporteResponse modifierChauffeur(@PathVariable UUID inscriptionId,
                                                     @Valid @RequestBody ModificationChauffeurRequest corps) {
        UUID prospecteurId = prospecteurConnecte.id();
        modification.parProspecteur(prospecteurId, inscriptionId, corps.versDomaine(), UtilisateurCourant.identifiant());
        return versReponse(mesChauffeurs.profil(prospecteurId, inscriptionId));
    }

    private ProfilChauffeurApporteResponse versReponse(ProfilChauffeurApporte p) {
        return new ProfilChauffeurApporteResponse(ProspectionRestMapper.versReponse(p.inscription()), p.profilCree(),
                p.fiche() == null ? null : p.fiche().niveau(), p.fiche() == null ? null : p.fiche().workStatusYango(),
                p.vehicule() == null ? null
                        : new VehiculeResponse(p.vehicule().immatriculation(), p.vehicule().marque(),
                                p.vehicule().modele()),
                DemandeVehiculeRestMapper.versReponse(p.demande()),
                modification.modifiableParProspecteur(p.inscription()),
                modification.modifiableParProspecteurJusqua(p.inscription()),
                modification.delaiProspecteur().toMinutes());
    }

    @PutMapping("/me/chauffeurs/{inscriptionId}/vehicule")
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Affecter au chauffeur un véhicule du parc, retrouvé par sa plaque")
    VehiculeResponse affecterVehicule(@PathVariable UUID inscriptionId,
                                      @Valid @RequestBody ChangementVehiculeRequest corps) {
        Vehicule v = mesChauffeurs.affecterVehicule(prospecteurConnecte.id(), inscriptionId, corps.immatriculation(),
                UtilisateurCourant.identifiant());
        return new VehiculeResponse(v.immatriculation(), v.marque(), v.modele());
    }

    @PostMapping("/me/chauffeurs/{inscriptionId}/vehicules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Nouveau véhicule pour le chauffeur : ajouté et lié, ou demandé à la gestion (ADR 0025)")
    AjoutVehiculeProspecteurResponse ajouterVehicule(@PathVariable UUID inscriptionId,
                                                     @Valid @RequestBody VehiculeRequest v) {
        ResultatAjoutVehicule r = mesChauffeurs.ajouterVehicule(prospecteurConnecte.id(), inscriptionId,
                new VehiculeACreer(v.marque(), v.modele(), v.annee() == null ? 0 : v.annee(), v.couleur(),
                        v.immatriculation(), v.boite()), UtilisateurCourant.identifiant());
        if (r.enAttente()) {
            var d = r.demande().vehicule();
            return new AjoutVehiculeProspecteurResponse(d.immatriculation(), d.marque(), d.modele(), true,
                    r.demande().id());
        }
        return new AjoutVehiculeProspecteurResponse(r.cree().immatriculation(), r.cree().marque(), r.cree().modele(),
                false, null);
    }

    @PatchMapping("/{id}/creation-directe")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Autoriser ou non le prospecteur à créer chauffeurs et véhicules sans validation (ADR 0025)")
    ProspecteurResponse creationDirecte(@PathVariable UUID id, @Valid @RequestBody ActivationRequest corps) {
        return ProspectionRestMapper.versReponse(
                prospecteurs.modifierCreationDirecte(id, corps.actif(), UtilisateurCourant.identifiant()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer la fiche d'un prospecteur (son compte Keycloak porte le même téléphone)")
    ProspecteurResponse creer(@Valid @RequestBody ProspecteurRequest corps) {
        return ProspectionRestMapper.versReponse(prospecteurs.creer(corps.nom(), corps.telephone(), corps.type(),
                corps.superviseurId(), Boolean.TRUE.equals(corps.creationDirecte()), UtilisateurCourant.identifiant()));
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
        return DecideurConnexion.prospecteur(prospecteurConnecte.id(), UtilisateurCourant.identifiant());
    }
}
