package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ParametresCreditRequest(@PositiveOrZero @Max(10_000_000) Long plafondPersonnalise, @NotNull Boolean retenueAutorisee) {
}
