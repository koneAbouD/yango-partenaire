package ci.tmk.partenaire.interfaces.rest.connexion;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Saisies;
import ci.tmk.partenaire.application.usecases.auth.GererSessionsAppareilUseCase;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.SessionAppareilResponse;
import ci.tmk.partenaire.interfaces.rest.auth.mapper.AuthRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Téléphones connectés d'un chauffeur ou d'un prospecteur (ADR 0029) : consultation et révocation par la gestion. */
@RestController
@RequestMapping("/api/v1/sessions-appareil")
@Tag(name = "Téléphones connectés")
@PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
@Validated
class SessionsAppareilController {

    private final GererSessionsAppareilUseCase sessions;
    private final Clock horloge;

    SessionsAppareilController(GererSessionsAppareilUseCase sessions, Clock horloge) {
        this.sessions = sessions;
        this.horloge = horloge;
    }

    @GetMapping
    @Operation(summary = "Sessions des téléphones d'un numéro, les plus récentes d'abord")
    List<SessionAppareilResponse> lister(@RequestParam @Pattern(regexp = Saisies.TELEPHONE,
            message = "numéro de téléphone attendu") String telephone) {
        Instant maintenant = horloge.instant();
        return sessions.lister(telephone).stream().map(s -> AuthRestMapper.versReponse(s, maintenant)).toList();
    }

    @PostMapping("/{id}/revocation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Fermer la session d'un téléphone : il devra refaire une connexion complète")
    void revoquer(@PathVariable UUID id) {
        sessions.revoquer(id, UtilisateurCourant.identifiant());
    }

}
