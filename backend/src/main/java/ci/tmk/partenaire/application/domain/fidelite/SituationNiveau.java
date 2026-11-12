package ci.tmk.partenaire.application.domain.fidelite;

import java.util.UUID;

/** Activité d'un chauffeur sur le mois écoulé, pour le classement mensuel. */
public record SituationNiveau(UUID chauffeurId, String yangoDriverId, String niveau, String workRuleId,
                              int courses, boolean retard, boolean offreBienvenueActive) {
}
