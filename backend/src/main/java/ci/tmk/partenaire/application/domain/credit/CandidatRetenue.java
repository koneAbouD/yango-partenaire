package ci.tmk.partenaire.application.domain.credit;

import java.util.UUID;

/** Chauffeur autorisant la retenue et ayant {@code du} FCFA d'échéances dues. */
public record CandidatRetenue(UUID chauffeurId, String yangoDriverId, long du) {
}
