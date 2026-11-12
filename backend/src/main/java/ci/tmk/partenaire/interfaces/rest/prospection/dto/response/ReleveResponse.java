package ci.tmk.partenaire.interfaces.rest.prospection.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReleveResponse(UUID id, UUID prospecteurId, String mois, long total, String statut, String validePar,
                             String canalPaiement, String reference, Instant payeLe, Instant calculeLe,
                             List<Ligne> lignes) {

    public record Ligne(UUID id, UUID chauffeurId, String type, long montant, String moisReference, int baremeVersion,
                        String detail) {
    }
}
