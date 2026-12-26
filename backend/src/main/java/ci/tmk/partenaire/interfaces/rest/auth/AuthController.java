package ci.tmk.partenaire.interfaces.rest.auth;

import java.util.UUID;

import ci.tmk.partenaire.application.usecases.auth.ConnecterParTelephoneUseCase;
import ci.tmk.partenaire.application.usecases.auth.ConnecterUseCase;
import ci.tmk.partenaire.application.usecases.auth.DeconnecterUseCase;
import ci.tmk.partenaire.application.usecases.auth.DefinirMotDePasseUseCase;
import ci.tmk.partenaire.application.usecases.auth.DemanderCodeOtpUseCase;
import ci.tmk.partenaire.application.usecases.auth.DemanderReinitialisationUseCase;
import ci.tmk.partenaire.application.usecases.auth.RafraichirJetonsUseCase;
import ci.tmk.partenaire.application.usecases.auth.RouvrirSessionAppareilUseCase;
import ci.tmk.partenaire.application.usecases.auth.SuivreDemandeConnexionUseCase;
import ci.tmk.partenaire.application.usecases.auth.VerifierCodeOtpUseCase;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.ConnexionTelephoneRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.ConnexionRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.DeconnexionRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.ReouvertureAppareilRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.DemandeCodeRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.MotDePasseRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.RafraichissementRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.ReinitialisationRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.SuiviDemandeRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.VerificationCodeRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.JetonsResponse;
import ci.tmk.partenaire.interfaces.rest.auth.mapper.AuthRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentification par le backend, comme VTC Manager (ADR 0013) : les applications n'appellent jamais Keycloak.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentification")
class AuthController {

    private final ConnecterUseCase connexion;
    private final ConnecterParTelephoneUseCase connexionTelephone;
    private final SuivreDemandeConnexionUseCase suiviDemande;
    private final DemanderCodeOtpUseCase demandeCode;
    private final VerifierCodeOtpUseCase verificationCode;
    private final RafraichirJetonsUseCase rafraichissement;
    private final DeconnecterUseCase deconnexion;
    private final DefinirMotDePasseUseCase motDePasse;
    private final DemanderReinitialisationUseCase reinitialisation;
    private final RouvrirSessionAppareilUseCase reouverture;

    AuthController(ConnecterUseCase connexion, ConnecterParTelephoneUseCase connexionTelephone,
                   SuivreDemandeConnexionUseCase suiviDemande,
                   DemanderCodeOtpUseCase demandeCode,
                   VerifierCodeOtpUseCase verificationCode, RafraichirJetonsUseCase rafraichissement,
                   DeconnecterUseCase deconnexion, DefinirMotDePasseUseCase motDePasse,
                   DemanderReinitialisationUseCase reinitialisation, RouvrirSessionAppareilUseCase reouverture) {
        this.connexion = connexion;
        this.connexionTelephone = connexionTelephone;
        this.suiviDemande = suiviDemande;
        this.demandeCode = demandeCode;
        this.verificationCode = verificationCode;
        this.rafraichissement = rafraichissement;
        this.deconnexion = deconnexion;
        this.motDePasse = motDePasse;
        this.reinitialisation = reinitialisation;
        this.reouverture = reouverture;
    }

    @PostMapping("/connexion")
    @Operation(summary = "Connexion de la gestion par identifiant (nom, courriel ou téléphone) et mot de passe")
    JetonsResponse connecter(@Valid @RequestBody ConnexionRequest corps) {
        return AuthRestMapper.versReponse(connexion.executer(corps.identifiant(), corps.motDePasse()));
    }

    @PostMapping
    @Operation(summary = "Connexion d'un chauffeur ou d'un prospecteur par son numéro (ADR 0015, 0017)",
            description = "Le numéro doit être celui d'un chauffeur actif du parc (base locale, sinon Fleet API) ou "
                    + "d'un prospecteur actif. Sur un téléphone déjà validé : 200 et les jetons. Sur un nouveau "
                    + "téléphone : 202 et une demande que valide le prospecteur, le superviseur ou la gestion. "
                    + "Code oublié : 202 dans tous les cas, validé par un administrateur (ADR 0041).")
    ResponseEntity<Object> connecterParTelephone(@Valid @RequestBody ConnexionTelephoneRequest corps,
                                                 HttpServletRequest requete) {
        // Adresse réelle du client : forward-headers-strategy=framework applique X-Forwarded-For derrière Nginx.
        return AuthRestMapper.versReponse(connexionTelephone.executer(corps.telephone(), requete.getRemoteAddr(),
                corps.appareilId(), corps.appareil(), Boolean.TRUE.equals(corps.codeOublie())));
    }

    @PostMapping("/demandes/{id}/suivi")
    @Operation(summary = "Suivre une connexion en attente de validation sur un nouveau téléphone (ADR 0017)",
            description = "200 et les jetons une fois acceptée (une seule fois) ; 202 tant qu'elle attend ; 401 si "
                    + "refusée, expirée ou si le jeton de suivi ne correspond pas.")
    ResponseEntity<Object> suivreDemande(@PathVariable UUID id, @Valid @RequestBody SuiviDemandeRequest corps) {
        return AuthRestMapper.versReponse(suiviDemande.executer(id, corps.jetonSuivi()));
    }

    @PostMapping("/otp/demande")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Envoyer un code de connexion par WhatsApp (réponse identique que le numéro ait un compte ou non)")
    void demanderCode(@Valid @RequestBody DemandeCodeRequest corps) {
        demandeCode.executer(corps.telephone());
    }

    @PostMapping("/otp/verification")
    @Operation(summary = "Vérifier le code reçu et obtenir les jetons")
    JetonsResponse verifierCode(@Valid @RequestBody VerificationCodeRequest corps) {
        return AuthRestMapper.versReponse(verificationCode.executer(corps.telephone(), corps.code()));
    }

    @PostMapping("/rafraichissement")
    @Operation(summary = "Nouveau jeton d'accès à partir du jeton de rafraîchissement")
    JetonsResponse rafraichir(@Valid @RequestBody RafraichissementRequest corps) {
        return AuthRestMapper.versReponse(rafraichissement.executer(corps.jetonRafraichissement()));
    }

    @PostMapping("/appareil/reouverture")
    @Operation(summary = "Rouvrir la session d'un téléphone déverrouillé par son code (ADR 0029)",
            description = "Jetons Keycloak neufs et nouveau jeton d'appareil, à ranger à la place de l'ancien. 401 si "
                    + "la session d'appareil est inconnue, révoquée, expirée ou présentée par un autre téléphone.")
    JetonsResponse rouvrirSurAppareil(@Valid @RequestBody ReouvertureAppareilRequest corps) {
        return AuthRestMapper.versReponse(reouverture.executer(corps.jetonAppareil(), corps.appareilId()));
    }

    @PostMapping("/deconnexion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Fermer la session Keycloak, et la session d'appareil si son jeton est fourni")
    void deconnecter(@Valid @RequestBody DeconnexionRequest corps) {
        deconnexion.executer(corps.jetonRafraichissement(), corps.jetonAppareil());
    }

    @PostMapping("/mot-de-passe")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'SUPERVISEUR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Choisir son mot de passe (gestion seulement : les comptes mobiles se connectent par numéro)")
    void definirMotDePasse(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MotDePasseRequest corps) {
        motDePasse.executer(jwt.getSubject(), corps.motDePasse());
    }

    @PostMapping("/mot-de-passe-oublie")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Courriel de réinitialisation du mot de passe (gestionnaires), réponse neutre")
    void motDePasseOublie(@Valid @RequestBody ReinitialisationRequest corps) {
        reinitialisation.executer(corps.email());
    }
}
