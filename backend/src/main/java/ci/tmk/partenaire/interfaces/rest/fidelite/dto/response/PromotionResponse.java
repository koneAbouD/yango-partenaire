package ci.tmk.partenaire.interfaces.rest.fidelite.dto.response;

import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.DefinitionRegle;

public record PromotionResponse(UUID id, String code, String libelle, boolean actif, Long budgetMax,
                                long budgetConsomme, DefinitionRegle definition) {
}
