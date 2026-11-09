package ci.tmk.partenaire.credit.web;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.chauffeur.ChauffeurConnecte;
import ci.tmk.partenaire.credit.Avance;
import ci.tmk.partenaire.credit.CreditService;
import ci.tmk.partenaire.credit.Remboursement;
import ci.tmk.partenaire.credit.SituationChauffeur;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chauffeurs")
@Tag(name = "Chauffeurs")
class SituationController {

    record Historique(List<Avance> avances, List<Remboursement> remboursements) {
    }

    private static final int LIMITE_HISTORIQUE = 100;

    private final CreditService credit;
    private final ChauffeurConnecte chauffeurConnecte;

    SituationController(CreditService credit, ChauffeurConnecte chauffeurConnecte) {
        this.credit = credit;
        this.chauffeurConnecte = chauffeurConnecte;
    }

    @GetMapping("/moi/situation")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    @Operation(summary = "Situation du chauffeur connecté")
    SituationChauffeur maSituation() {
        return credit.situation(chauffeurConnecte.id());
    }

    @GetMapping("/{id}/situation")
    @PreAuthorize("hasAnyRole('CHAUFFEUR', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Encours, plafond, crédit disponible, niveau, prochaine échéance, solde Yango")
    SituationChauffeur situation(@PathVariable UUID id) {
        chauffeurConnecte.verifierAcces(id);
        return credit.situation(id);
    }

    @GetMapping("/moi/historique")
    @PreAuthorize("hasRole('CHAUFFEUR')")
    Historique monHistorique() {
        return historiqueDe(chauffeurConnecte.id());
    }

    @GetMapping("/{id}/historique")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Avances et remboursements (dont retenues) d'un chauffeur")
    Historique historique(@PathVariable UUID id) {
        return historiqueDe(id);
    }

    private Historique historiqueDe(UUID chauffeurId) {
        return new Historique(credit.avances(Optional.of(chauffeurId), Optional.empty(), LIMITE_HISTORIQUE),
                credit.remboursements(chauffeurId, LIMITE_HISTORIQUE));
    }
}
