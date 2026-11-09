package ci.tmk.partenaire.notification.web;

import java.util.List;

import ci.tmk.partenaire.chauffeur.ChauffeurConnecte;
import ci.tmk.partenaire.notification.NotificationEnvoyee;
import ci.tmk.partenaire.notification.Notifications;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasRole('CHAUFFEUR')")
@Tag(name = "Notifications du chauffeur")
class MesNotificationsController {

    record Appareil(@NotBlank String jetonPush, @NotBlank @Pattern(regexp = "android|ios|web") String plateforme) {
    }

    private final Notifications notifications;
    private final ChauffeurConnecte chauffeurConnecte;

    MesNotificationsController(Notifications notifications, ChauffeurConnecte chauffeurConnecte) {
        this.notifications = notifications;
        this.chauffeurConnecte = chauffeurConnecte;
    }

    @GetMapping
    List<NotificationEnvoyee> mesNotifications() {
        return notifications.duChauffeur(chauffeurConnecte.id(), 100);
    }

    @PostMapping("/appareils")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Enregistrer le jeton push (FCM) de l'appareil")
    void enregistrerAppareil(@Valid @RequestBody Appareil corps) {
        notifications.enregistrerAppareil(chauffeurConnecte.id(), corps.jetonPush(), corps.plateforme());
    }
}
