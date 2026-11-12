package ci.tmk.partenaire.interfaces.rest.recouvrement.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DetteEnRetardResponse(UUID avanceId, UUID chauffeurId, String nom, String telephone, String statut,
                                    long restant, Instant plusAncienneEcheance, long joursRetard,
                                    boolean contentieuxPropose) {
}
