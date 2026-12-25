package ci.tmk.partenaire.interfaces.rest.chauffeur;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Statut;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.chauffeur.VerificationNumero;
import ci.tmk.partenaire.application.usecases.chauffeur.DemanderChangementNumeroUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.TraiterChangementNumeroUseCase;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.AcceptationNumeroRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ChangementNumeroGestionRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ChangementNumeroRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.RefusNumeroRequest;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.ChangementNumeroATraiterResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.ChangementNumeroResponse;
import ci.tmk.partenaire.interfaces.rest.common.ChauffeurConnecte;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Changement de numéro d'un chauffeur (ADR 0037) : demande par le chauffeur, vérification par la gestion. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Changement de numéro")
class ChangementNumeroController {

    private final DemanderChangementNumeroUseCase demandes;
    private final TraiterChangementNumeroUseCase traitement;
    private final ChauffeurConnecte chauffeurConnecte;
    private final Clock horloge;

    ChangementNumeroController(DemanderChangementNumeroUseCase demandes, TraiterChangementNumeroUseCase traitement,
                               ChauffeurConnecte chauffeurConnecte, Clock horloge) {
        this.demandes = demandes;
        this.traitement = traitement;
        this.chauffeurConnecte = chauffeurConnecte;
        this.horloge = horloge;
    }

    @GetMapping("/chauffeurs/moi/changement-numero")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @Operation(summary = "Dernière demande de changement de numéro du chauffeur connecté (204 s'il n'y en a pas)")
    ResponseEntity<ChangementNumeroResponse> maDemande() {
        return demandes.derniere(chauffeurConnecte.id()).map(this::versReponse)
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/chauffeurs/moi/changement-numero")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Demander à changer de numéro ; rien ne change avant la vérification par la gestion",
            description = "Le jeton d'appareil, sorti du coffre par le code d'accès, prouve que le code a été saisi. "
                    + "Refus : NUMERO_DEJA_UTILISE, NUMERO_IDENTIQUE, NUMERO_PARTAGE, CHANGEMENT_RECENT, "
                    + "DEMANDE_EN_COURS, SESSION_A_ROUVRIR.")
    ChangementNumeroResponse demander(@Valid @RequestBody ChangementNumeroRequest corps) {
        return versReponse(demandes.parChauffeur(chauffeurConnecte.id(), corps.nouveauTelephone(),
                corps.jetonAppareil(), corps.appareilId(), UtilisateurCourant.identifiant()));
    }

    @DeleteMapping("/chauffeurs/moi/changement-numero")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Annuler sa demande tant qu'elle n'est pas acceptée")
    void annuler() {
        demandes.annuler(chauffeurConnecte.id(), UtilisateurCourant.identifiant());
    }

    @PostMapping("/chauffeurs/{id}/changement-numero")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Créer la demande d'un chauffeur qui n'a plus accès à l'application ; elle reste à vérifier")
    void creer(@PathVariable UUID id, @Valid @RequestBody ChangementNumeroGestionRequest corps) {
        demandes.parGestion(id, corps.nouveauTelephone(), UtilisateurCourant.identifiant());
    }

    @GetMapping("/changements-numero")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Changements de numéro à vérifier, les plus anciens d'abord ; le nouveau numéro n'est pas montré")
    List<ChangementNumeroATraiterResponse> aTraiter() {
        return traitement.aTraiter(UtilisateurCourant.identifiant(),
                UtilisateurCourant.estAdministrateur()).stream().map(a -> {
            DemandeChangementNumero d = a.demande();
            return new ChangementNumeroATraiterResponse(d.id(), d.chauffeurId(), a.nom(), d.ancienTelephone(),
                    d.origine(), a.prospecteur(), d.statut() == Statut.EN_COURS, d.creeLe(), d.expireLe(),
                    a.essaisRestants(), a.secondePersonneRequise());
        }).toList();
    }

    @PostMapping("/changements-numero/{id}/acceptation")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Accepter après les appels : le numéro change chez Yango puis ici, les sessions sont fermées",
            description = "Refus : NUMERO_NON_CONFORME (numéro dicté différent), IDENTITE_A_VERIFIER, DEMANDE_CLOSE, "
                    + "DEMANDE_EN_COURS, SECONDE_PERSONNE_REQUISE (demande créée par soi, sauf ADMIN) ; Yango : MODIFICATION_REFUSEE, YANGO_INDISPONIBLE (la demande reste ouverte).")
    void accepter(@PathVariable UUID id, @Valid @RequestBody AcceptationNumeroRequest corps) {
        traitement.accepter(id, new VerificationNumero(corps.ancienNumero(), corps.identiteVerifiee(), corps.motif(),
                corps.numeroDicte()), UtilisateurCourant.identifiant(), UtilisateurCourant.estAdministrateur());
    }

    @PostMapping("/changements-numero/{id}/refus")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Refuser, avec un motif montré au chauffeur")
    void refuser(@PathVariable UUID id, @Valid @RequestBody RefusNumeroRequest corps) {
        traitement.refuser(id, corps.motif(), UtilisateurCourant.identifiant());
    }

    private ChangementNumeroResponse versReponse(DemandeChangementNumero d) {
        boolean expiree = d.expiree(horloge.instant());
        return new ChangementNumeroResponse(expiree ? Statut.EXPIREE : d.statut(),
                Telephones.masquer(d.nouveauTelephone()), d.creeLe(), d.expireLe(),
                d.statut() == Statut.REFUSEE ? d.motif() : null);
    }
}
