package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.Instant;
import java.util.UUID;

public record FicheChauffeur(
        UUID id,
        String yangoDriverId,
        String prenom,
        String nom,
        String telephone,
        StatutChauffeur statut,
        String workStatusYango,
        Instant workStatusDepuis,
        String currentStatusYango,
        String workRuleId,
        Long soldeYango,
        Long limiteSoldeYango,
        String niveau,
        Long plafondPersonnalise,
        boolean retenueAutorisee,
        UUID prospecteurId,
        UUID parrainId,
        Instant majYangoLe) {

    public String nomComplet() {
        String complet = ((prenom == null ? "" : prenom) + " " + (nom == null ? "" : nom)).trim();
        return complet.isEmpty() ? telephone : complet;
    }

    public boolean licencie() {
        return "fired".equals(workStatusYango);
    }
}
