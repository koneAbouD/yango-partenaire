package ci.tmk.partenaire.interfaces.rest.chauffeur;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.usecases.chauffeur.ModifierChauffeurUseCase;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ModificationChauffeurRequest;
import ci.tmk.partenaire.application.domain.chauffeur.FiltreChauffeurs;
import ci.tmk.partenaire.application.domain.chauffeur.StatutChauffeur;
import ci.tmk.partenaire.application.usecases.activite.GetActiviteUseCase;
import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeurYango;
import ci.tmk.partenaire.application.usecases.chauffeur.ChangerVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.LireIdentiteChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.GetChauffeursUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ModifierParametresCreditUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetAvancesUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetRemboursementsUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetSituationChauffeurUseCase;
import ci.tmk.partenaire.interfaces.rest.avance.mapper.AvanceRestMapper;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ChangementVehiculeRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ParametresCreditRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.ActiviteJourResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.FicheChauffeurResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.IdentiteChauffeurResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.HistoriqueResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.SituationResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.VehiculeResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.mapper.ChauffeurRestMapper;
import ci.tmk.partenaire.interfaces.rest.common.ChauffeurConnecte;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chauffeurs")
@Tag(name = "Chauffeurs")
class ChauffeurController {

    private static final int LIMITE_HISTORIQUE = 100;

    private final GetChauffeursUseCase chauffeurs;
    private final ModifierParametresCreditUseCase parametresCredit;
    private final GetSituationChauffeurUseCase situation;
    private final GetAvancesUseCase avances;
    private final GetRemboursementsUseCase remboursements;
    private final GetActiviteUseCase activite;
    private final ChauffeurConnecte chauffeurConnecte;
    private final ChangerVehiculeUseCase changementVehicule;
    private final LireIdentiteChauffeurUseCase lectureIdentite;
    private final ModifierChauffeurUseCase modification;

    ChauffeurController(GetChauffeursUseCase chauffeurs, ModifierParametresCreditUseCase parametresCredit,
                        GetSituationChauffeurUseCase situation, GetAvancesUseCase avances,
                        GetRemboursementsUseCase remboursements, GetActiviteUseCase activite,
                        ChauffeurConnecte chauffeurConnecte, ChangerVehiculeUseCase changementVehicule,
                        ModifierChauffeurUseCase modification, LireIdentiteChauffeurUseCase lectureIdentite) {
        this.chauffeurs = chauffeurs;
        this.lectureIdentite = lectureIdentite;
        this.parametresCredit = parametresCredit;
        this.situation = situation;
        this.avances = avances;
        this.remboursements = remboursements;
        this.activite = activite;
        this.chauffeurConnecte = chauffeurConnecte;
        this.changementVehicule = changementVehicule;
        this.modification = modification;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Liste filtrée des chauffeurs")
    List<FicheChauffeurResponse> lister(@RequestParam(required = false) StatutChauffeur statut,
                                        @RequestParam(required = false) String niveau,
                                        @RequestParam(required = false) String workStatus,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "50") int limite,
                                        @RequestParam(defaultValue = "0") int offset) {
        return chauffeurs.rechercher(new FiltreChauffeurs(statut, niveau, workStatus, q, limite, offset)).stream()
                .map(ChauffeurRestMapper::versReponse).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Fiche d'un chauffeur")
    FicheChauffeurResponse lire(@PathVariable UUID id) {
        return ChauffeurRestMapper.versReponse(chauffeurs.parId(id));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Modifier l'identité d'un chauffeur du parc, sans délai, chez Yango puis ici (ADR 0026)")
    FicheChauffeurResponse modifier(@PathVariable UUID id, @Valid @RequestBody ModificationChauffeurRequest corps) {
        return ChauffeurRestMapper.versReponse(
                modification.chauffeurParGestion(id, corps.versDomaine(), UtilisateurCourant.identifiant()));
    }

    @PatchMapping("/{id}/credit")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Plafond personnalisé et autorisation de retenue sur le solde Yango")
    FicheChauffeurResponse modifierCredit(@PathVariable UUID id, @Valid @RequestBody ParametresCreditRequest corps) {
        return ChauffeurRestMapper.versReponse(parametresCredit.executer(id, corps.plafondPersonnalise(),
                corps.retenueAutorisee(), UtilisateurCourant.identifiant()));
    }

    @GetMapping("/moi/situation")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @Operation(summary = "Situation du chauffeur connecté")
    SituationResponse maSituation() {
        return ChauffeurRestMapper.versReponse(situation.executer(chauffeurConnecte.id()));
    }

    @GetMapping("/moi/vehicule")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @Operation(summary = "Véhicule lié au chauffeur connecté chez Yango (204 s'il n'en a pas)")
    ResponseEntity<VehiculeResponse> monVehicule() {
        return chauffeurs.vehicule(chauffeurConnecte.id()).map(ChauffeurRestMapper::versReponse)
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/moi/vehicule")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @Operation(summary = "Changer de véhicule par la plaque d'un véhicule du parc (ADR 0016)",
            description = "Détache l'ancien véhicule chez Yango puis lie le nouveau. Tout véhicule du parc peut être "
                    + "pris, quel que soit son statut ; un véhicule peut être partagé entre plusieurs chauffeurs. "
                    + "Plafonné sur 24 h : TROP_DE_CHANGEMENTS.")
    VehiculeResponse changerVehicule(@Valid @RequestBody ChangementVehiculeRequest corps) {
        return ChauffeurRestMapper.versReponse(changementVehicule.parChauffeur(chauffeurConnecte.id(),
                corps.immatriculation(), UtilisateurCourant.identifiant()));
    }

    @GetMapping("/{id}/identite")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Identité du chauffeur lue chez Yango (permis, dates), pour sa modification ; lecture tracée",
            description = "ADR 0032. Pas de profil Yango : PROFIL_YANGO_ABSENT ; Yango injoignable : YANGO_INDISPONIBLE.")
    IdentiteChauffeurResponse identite(@PathVariable UUID id) {
        IdentiteChauffeurYango i = lectureIdentite.executer(id, UtilisateurCourant.identifiant());
        return new IdentiteChauffeurResponse(i.prenom(), i.nom(), i.telephone(), i.numeroPermis(), i.permisPays(),
                i.permisDelivreLe(), i.permisExpireLe(), i.dateNaissance(), i.conduitDepuis());
    }

    @GetMapping("/{id}/vehicule")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Véhicule lié au chauffeur chez Yango (204 s'il n'en a pas)")
    ResponseEntity<VehiculeResponse> vehicule(@PathVariable UUID id) {
        return chauffeurs.vehicule(id).map(ChauffeurRestMapper::versReponse)
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/{id}/vehicule")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Affecter un véhicule du parc au chauffeur, ou changer le sien (ADR 0030)",
            description = "Par la plaque d'un véhicule du parc. Détache l'ancien véhicule chez Yango puis lie le "
                    + "nouveau ; origine GESTION dans l'historique, chauffeur prévenu (VEHICULE_AFFECTE).")
    VehiculeResponse affecterVehicule(@PathVariable UUID id, @Valid @RequestBody ChangementVehiculeRequest corps) {
        return ChauffeurRestMapper.versReponse(changementVehicule.affecter(id, corps.immatriculation(),
                UtilisateurCourant.identifiant()));
    }

    @GetMapping("/{id}/situation")
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Encours, plafond, crédit disponible, niveau, prochaine échéance, solde Yango")
    SituationResponse situation(@PathVariable UUID id) {
        chauffeurConnecte.verifierAcces(id);
        return ChauffeurRestMapper.versReponse(situation.executer(id));
    }

    @GetMapping("/moi/historique")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    HistoriqueResponse monHistorique() {
        return historiqueDe(chauffeurConnecte.id());
    }

    @GetMapping("/{id}/historique")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Avances et remboursements (dont retenues) d'un chauffeur")
    HistoriqueResponse historique(@PathVariable UUID id) {
        return historiqueDe(id);
    }

    @GetMapping("/{id}/activite")
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Activité journalière (courses terminées, annulations, revenu, marge partenaire)")
    List<ActiviteJourResponse> activite(@PathVariable UUID id,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        chauffeurConnecte.verifierAcces(id);
        return activite.parJour(id, du, au).stream().map(ChauffeurRestMapper::versReponse).toList();
    }

    private HistoriqueResponse historiqueDe(UUID chauffeurId) {
        return new HistoriqueResponse(
                AvanceRestMapper.versReponses(avances.rechercher(chauffeurId, null, LIMITE_HISTORIQUE)),
                remboursements.executer(chauffeurId, LIMITE_HISTORIQUE).stream()
                        .map(ChauffeurRestMapper::versReponse).toList(),
                chauffeurs.changementsVehicule(chauffeurId, LIMITE_HISTORIQUE).stream()
                        .map(ChauffeurRestMapper::versReponse).toList());
    }
}
