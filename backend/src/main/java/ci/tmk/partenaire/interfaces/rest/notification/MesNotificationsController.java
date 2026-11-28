package ci.tmk.partenaire.interfaces.rest.notification;

import java.util.List;

import ci.tmk.partenaire.application.usecases.notification.ConsulterNotificationsUseCase;
import ci.tmk.partenaire.interfaces.rest.common.ChauffeurConnecte;
import ci.tmk.partenaire.interfaces.rest.notification.dto.request.AppareilRequest;
import ci.tmk.partenaire.interfaces.rest.notification.dto.response.NotificationResponse;
import ci.tmk.partenaire.interfaces.rest.notification.mapper.NotificationRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    private final ConsulterNotificationsUseCase notifications;
    private final ChauffeurConnecte chauffeurConnecte;

    MesNotificationsController(ConsulterNotificationsUseCase notifications, ChauffeurConnecte chauffeurConnecte) {
        this.notifications = notifications;
        this.chauffeurConnecte = chauffeurConnecte;
    }

    @GetMapping
    List<NotificationResponse> mesNotifications() {
        return NotificationRestMapper.versReponses(notifications.duChauffeur(chauffeurConnecte.id(), 100));
    }

    @PostMapping("/appareils")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Enregistrer le jeton push (FCM) de l'appareil")
    void enregistrerAppareil(@Valid @RequestBody AppareilRequest corps) {
        notifications.enregistrerAppareil(chauffeurConnecte.id(), corps.jetonPush(), corps.plateforme());
    }

    @DeleteMapping("/appareils/{jetonPush}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer l'appareil à la déconnexion (seulement un appareil du chauffeur connecté)")
    void supprimerAppareil(@PathVariable String jetonPush) {
        notifications.supprimerAppareil(chauffeurConnecte.id(), jetonPush);
    }
}
