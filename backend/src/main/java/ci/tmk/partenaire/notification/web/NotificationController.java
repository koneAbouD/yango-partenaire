package ci.tmk.partenaire.notification.web;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import ci.tmk.partenaire.commun.securite.UtilisateurCourant;
import ci.tmk.partenaire.notification.NotificationEnvoyee;
import ci.tmk.partenaire.notification.Notifications;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alertes")
@PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'SUPERVISEUR')")
@Tag(name = "Alertes du back-office")
class NotificationController {

    private final Notifications notifications;

    NotificationController(Notifications notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(summary = "Alertes non lues pour les rôles de l'utilisateur")
    List<NotificationEnvoyee> alertes(Authentication auth, @RequestParam(defaultValue = "100") int limite) {
        Set<String> roles = auth.getAuthorities().stream()
                .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                .collect(Collectors.toSet());
        return notifications.alertesNonLues(roles, Math.min(limite, 500));
    }

    @PostMapping("/{id}/lue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void marquerLue(@PathVariable UUID id) {
        notifications.marquerLue(id, UtilisateurCourant.identifiant());
    }
}
