package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SituationResponse(UUID chauffeurId, String nom, String niveau, long plafond, long encours,
                                long enAttente, long creditDisponible, Instant prochaineEcheance,
                                long montantProchaineEcheance, boolean retenueAutomatiqueActive, Long soldeYango,
                                long points, List<String> motifsBlocage) {
}
