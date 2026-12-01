package ci.tmk.partenaire.interfaces.rest.chauffeur;

import java.time.Clock;
import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.prospection.DemandeVehicule;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.DetailVehiculeYango;
import ci.tmk.partenaire.application.domain.yango.FicheVehicule;
import ci.tmk.partenaire.application.domain.yango.ModificationVehicule;
import ci.tmk.partenaire.application.domain.yango.VehiculeDuParc;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.usecases.chauffeur.ConsulterVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.DemandesVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.GererVehiculesParcUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ModifierVehiculeUseCase;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.AjoutVehiculeRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ModificationVehiculeRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.DemandeVehiculeResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.FicheVehiculeResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.VehiculeParcResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.mapper.DemandeVehiculeRestMapper;
import ci.tmk.partenaire.interfaces.rest.common.MotifRequest;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Véhicules du parc vus du back-office : liste, ajout chez Yango, lien facultatif à un chauffeur (ADR 0023), fiche et
 * modification (ADR 0031).
 */
@RestController
@RequestMapping("/api/v1/vehicules")
@Tag(name = "Véhicules")
class VehiculeParcController {

    private final GererVehiculesParcUseCase vehicules;
    private final DemandesVehiculeUseCase demandes;
    private final ConsulterVehiculeUseCase consultation;
    private final ModifierVehiculeUseCase modification;
    private final Clock horloge;

    VehiculeParcController(GererVehiculesParcUseCase vehicules, DemandesVehiculeUseCase demandes,
                           ConsulterVehiculeUseCase consultation, ModifierVehiculeUseCase modification, Clock horloge) {
        this.vehicules = vehicules;
        this.demandes = demandes;
        this.consultation = consultation;
        this.modification = modification;
        this.horloge = horloge;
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
    List<VehiculeParcResponse> lister(@RequestParam(required = false) String q,
                                      @RequestParam(defaultValue = "200") int limite) {
        return vehicules.lister(q == null ? null : q.strip(), limite).stream().map(VehiculeParcController::versReponse).toList();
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

    @GetMapping("/{yangoCarId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'SUPERVISEUR')")
    @Operation(summary = "Fiche d'un véhicule du parc, lue chez Yango (copie locale si Yango ne répond pas)")
    FicheVehiculeResponse fiche(@PathVariable @Pattern(regexp = Saisies.IDENTIFIANT) String yangoCarId) {
        return versReponse(consultation.executer(yangoCarId));
    }

    @PatchMapping("/{yangoCarId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Modifier un véhicule du parc chez Yango puis ici (ADR 0031)",
            description = "Champ absent ou vide : inchangé. Plaque déjà portée par un autre véhicule : VEHICULE_EXISTANT.")
    FicheVehiculeResponse modifier(@PathVariable @Pattern(regexp = Saisies.IDENTIFIANT) String yangoCarId,
                                   @Valid @RequestBody ModificationVehiculeRequest corps) {
        ModificationVehicule saisie = ModificationVehicule.saisie(corps.marque(), corps.modele(), corps.annee(),
                corps.couleur(), corps.immatriculation(), corps.boite(), corps.statut(),
                Year.now(horloge.withZone(Horaires.FUSEAU_METIER)));
        return versReponse(modification.executer(yangoCarId, saisie, UtilisateurCourant.identifiant()));
    }

    private static FicheVehiculeResponse versReponse(FicheVehicule f) {
        DetailVehiculeYango v = f.vehicule();
        return new FicheVehiculeResponse(v.yangoCarId(), v.immatriculation(), v.marque(), v.modele(), v.annee(),
                v.couleur() == null ? null : v.couleur().name(), v.couleurYango(),
                v.boite() == null ? null : v.boite().name(), v.statut(), v.indicatif(), f.conducteurs(),
                f.chauffeurs().stream().map(c -> new FicheVehiculeResponse.ChauffeurLie(c.id(), c.nomComplet(),
                        Telephones.masquer(c.telephone()), c.statut() == null ? null : c.statut().name())).toList(),
                f.historique().stream().map(a -> new FicheVehiculeResponse.Affectation(a.date(), a.chauffeurId(),
                        a.chauffeur(), a.evenement().name(), a.origine().name())).toList(),
                f.aJour());
    }

    private static VehiculeParcResponse versReponse(VehiculeDuParc d) {
        VehiculeParcYango v = d.vehicule();
        return new VehiculeParcResponse(v.yangoCarId(), v.immatriculation(), v.marque(), v.modele(), v.annee(),
                v.couleur(), v.statut(), d.conducteurs(), d.majLe());
    }
}
