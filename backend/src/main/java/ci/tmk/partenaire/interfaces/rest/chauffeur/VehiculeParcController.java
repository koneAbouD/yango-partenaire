package ci.tmk.partenaire.interfaces.rest.chauffeur;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.DemandeVehicule;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.VehiculeDuParc;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.usecases.chauffeur.DemandesVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.GererVehiculesParcUseCase;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.AjoutVehiculeRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.DemandeVehiculeResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.VehiculeParcResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.mapper.DemandeVehiculeRestMapper;
import ci.tmk.partenaire.interfaces.rest.common.MotifRequest;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Véhicules du parc vus du back-office : liste, ajout chez Yango, lien facultatif à un chauffeur (ADR 0023). */
@RestController
@RequestMapping("/api/v1/vehicules")
@Tag(name = "Véhicules")
class VehiculeParcController {

    private final GererVehiculesParcUseCase vehicules;
    private final DemandesVehiculeUseCase demandes;

    VehiculeParcController(GererVehiculesParcUseCase vehicules, DemandesVehiculeUseCase demandes) {
        this.vehicules = vehicules;
        this.demandes = demandes;
    }

    @GetMapping("/demandes")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Nouveaux véhicules demandés par les prospecteurs (ADR 0025), un ou plusieurs"
            + " statuts (statut=ACCEPTEE,REFUSEE) ; en attente par défaut")
    List<DemandeVehiculeResponse> demandes(@RequestParam(required = false) Set<DemandeVehicule.Statut> statut,
                                           @RequestParam(defaultValue = "200") int limite) {
        Set<DemandeVehicule.Statut> filtre = statut == null ? Set.of(DemandeVehicule.Statut.EN_ATTENTE) : statut;
        return demandes.rechercher(filtre, limite).stream().map(DemandeVehiculeRestMapper::versReponse).toList();
    }

    @PostMapping("/demandes/{id}/acceptation")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Accepter : le véhicule est créé chez Yango et lié au chauffeur")
    VehiculeParcResponse accepter(@PathVariable UUID id) {
        VehiculeParcYango v = demandes.accepter(id, UtilisateurCourant.identifiant());
        return new VehiculeParcResponse(v.yangoCarId(), v.immatriculation(), v.marque(), v.modele(), v.annee(),
                v.couleur(), v.statut(), List.of(), null);
    }

    @PostMapping("/demandes/{id}/refus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    void refuser(@PathVariable UUID id, @Valid @RequestBody MotifRequest corps) {
        demandes.refuser(id, corps.motif(), UtilisateurCourant.identifiant());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'SUPERVISEUR')")
    @Operation(summary = "Véhicules du parc (copie synchronisée), recherche par plaque, marque ou modèle")
    List<VehiculeParcResponse> lister(@RequestParam(required = false) String q) {
        return vehicules.lister(q == null ? null : q.strip()).stream().map(VehiculeParcController::versReponse).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Ajouter un véhicule au parc Yango, et le lier à un chauffeur si demandé")
    VehiculeParcResponse ajouter(@Valid @RequestBody AjoutVehiculeRequest corps) {
        var v = corps.vehicule();
        VehiculeParcYango cree = vehicules.ajouter(new VehiculeACreer(v.marque(), v.modele(),
                v.annee() == null ? 0 : v.annee(), v.couleur(), v.immatriculation(), v.boite()),
                corps.chauffeurId(), UtilisateurCourant.identifiant());
        return new VehiculeParcResponse(cree.yangoCarId(), cree.immatriculation(), cree.marque(), cree.modele(),
                cree.annee(), cree.couleur(), cree.statut(), List.of(), null);
    }

    private static VehiculeParcResponse versReponse(VehiculeDuParc d) {
        VehiculeParcYango v = d.vehicule();
        return new VehiculeParcResponse(v.yangoCarId(), v.immatriculation(), v.marque(), v.modele(), v.annee(),
                v.couleur(), v.statut(), d.conducteurs(), d.majLe());
    }
}
