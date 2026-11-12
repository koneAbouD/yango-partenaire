package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ParametresCreditRequest(@PositiveOrZero Long plafondPersonnalise, @NotNull Boolean retenueAutorisee) {
}
