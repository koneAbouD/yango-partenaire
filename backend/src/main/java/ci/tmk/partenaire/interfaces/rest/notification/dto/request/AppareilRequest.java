package ci.tmk.partenaire.interfaces.rest.notification.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AppareilRequest(@NotBlank @Size(max = 4096) @Pattern(regexp = "^[A-Za-z0-9:_-]+$", message = "jeton push invalide") String jetonPush,
                             @NotBlank @Pattern(regexp = "(?i)android|ios|web", message = "android, ios ou web") String plateforme) {
}
