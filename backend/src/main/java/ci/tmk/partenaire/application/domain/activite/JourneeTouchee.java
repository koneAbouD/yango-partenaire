package ci.tmk.partenaire.application.domain.activite;

import java.time.LocalDate;

/** Journée d'un chauffeur Yango à recalculer après une synchronisation. */
public record JourneeTouchee(String yangoDriverId, LocalDate date) {
}
