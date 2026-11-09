package ci.tmk.partenaire.credit.web;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.chauffeur.ChauffeurConnecte;
import ci.tmk.partenaire.commun.ExceptionMetier;
import ci.tmk.partenaire.commun.securite.UtilisateurCourant;
import ci.tmk.partenaire.credit.Avance;
import ci.tmk.partenaire.credit.CreditService;
import ci.tmk.partenaire.credit.StatutAvance;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/avances")
@Tag(name = "Avances", description = "Demandes de recharge, validation, remise de dette")
class AvanceController {

    record DemandeAvance(UUID chauffeurId, @NotNull @Positive Long montant) {
    }

    enum Decision { VALIDER, REFUSER }

    record DecisionValidation(@NotNull Decision decision, String motif) {
    }

    record Motif(@NotBlank String motif) {
    }

    private final CreditService credit;
    private final ChauffeurConnecte chauffeurConnecte;

    AvanceController(CreditService credit, ChauffeurConnecte chauffeurConnecte) {
        this.credit = credit;
        this.chauffeurConnecte = chauffeurConnecte;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Demander une avance (le chauffeur pour lui-même, le gestionnaire pour un chauffeur)")
    Avance demander(@Valid @RequestBody DemandeAvance corps, Authentication auth,
                    @RequestHeader(name = "Idempotency-Key", required = false) String cle) {
        UUID chauffeurId;
        if (estGestionnaire(auth)) {
            if (corps.chauffeurId() == null) {
                throw new ExceptionMetier("CHAUFFEUR_OBLIGATOIRE", "Le chauffeur est obligatoire");
            }
            chauffeurId = corps.chauffeurId();
        } else {
            chauffeurId = chauffeurConnecte.id();
        }
        return credit.demander(chauffeurId, corps.montant(), UtilisateurCourant.identifiant(), cle);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Avances filtrées (file de validation : statut=DEMANDEE)")
    List<Avance> lister(@RequestParam(required = false) UUID chauffeurId,
                        @RequestParam(required = false) StatutAvance statut,
                        @RequestParam(defaultValue = "100") int limite) {
        return credit.avances(Optional.ofNullable(chauffeurId), Optional.ofNullable(statut), limite);
    }

    @GetMapping("/mes-avances")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    List<Avance> mesAvances(@RequestParam(defaultValue = "50") int limite) {
        return credit.avances(Optional.of(chauffeurConnecte.id()), Optional.empty(), limite);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    Avance lire(@PathVariable UUID id) {
        Avance avance = credit.lire(id);
        chauffeurConnecte.verifierAcces(avance.chauffeurId());
        return avance;
    }

    @PostMapping("/{id}/validation")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Valider (déclenche la recharge Yango) ou refuser une avance")
    Avance decider(@PathVariable UUID id, @Valid @RequestBody DecisionValidation corps) {
        String par = UtilisateurCourant.identifiant();
        return corps.decision() == Decision.VALIDER ? credit.valider(id, par) : credit.refuser(id, corps.motif(), par);
    }

    @PostMapping("/{id}/annulation")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Remise de dette (double validation par deux administrateurs)")
    Avance annuler(@PathVariable UUID id, @Valid @RequestBody Motif corps) {
        return credit.annuler(id, corps.motif(), UtilisateurCourant.identifiant());
    }

    @PostMapping("/{id}/contentieux")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Passer une dette en contentieux")
    Avance contentieux(@PathVariable UUID id, @Valid @RequestBody Motif corps) {
        return credit.passerEnContentieux(id, corps.motif(), UtilisateurCourant.identifiant());
    }

    private static boolean estGestionnaire(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_GESTIONNAIRE") || a.getAuthority().equals("ROLE_ADMIN"));
    }
}
