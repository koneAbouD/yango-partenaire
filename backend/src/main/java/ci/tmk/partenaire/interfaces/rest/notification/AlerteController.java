package ci.tmk.partenaire.interfaces.rest.notification;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.usecases.notification.ConsulterNotificationsUseCase;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.notification.dto.response.NotificationResponse;
import ci.tmk.partenaire.interfaces.rest.notification.mapper.NotificationRestMapper;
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
class AlerteController {

    private final ConsulterNotificationsUseCase notifications;

    AlerteController(ConsulterNotificationsUseCase notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(summary = "Alertes non lues pour les rôles de l'utilisateur")
    List<NotificationResponse> alertes(Authentication auth, @RequestParam(defaultValue = "100") int limite) {
        Set<String> roles = auth.getAuthorities().stream()
                .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                .collect(Collectors.toSet());
        return NotificationRestMapper.versReponses(notifications.alertesNonLues(roles, limite));
    }

    @PostMapping("/{id}/lue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void marquerLue(@PathVariable UUID id) {
        notifications.marquerLue(id, UtilisateurCourant.identifiant());
    }
}
