package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.UUID;

public record FicheChauffeurResponse(UUID id, String yangoDriverId, String prenom, String nom, String telephone,
                                     String statut, String workStatusYango, Instant workStatusDepuis,
                                     String currentStatusYango, String workRuleId, Long soldeYango,
                                     Long limiteSoldeYango, String niveau, Long plafondPersonnalise,
                                     boolean retenueAutorisee, UUID prospecteurId, UUID parrainId,
                                     Instant majYangoLe) {
}
