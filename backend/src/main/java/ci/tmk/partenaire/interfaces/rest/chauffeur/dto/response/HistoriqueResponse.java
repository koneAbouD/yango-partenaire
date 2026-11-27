package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.util.List;

import ci.tmk.partenaire.interfaces.rest.avance.dto.response.AvanceResponse;

public record HistoriqueResponse(List<AvanceResponse> avances, List<RemboursementResponse> remboursements,
                                 List<ChangementVehiculeResponse> changementsVehicule) {
}
