package ci.tmk.partenaire.interfaces.rest.notification.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AppareilRequest(@NotBlank String jetonPush, @NotBlank @Pattern(regexp = "android|ios|web") String plateforme) {
}
