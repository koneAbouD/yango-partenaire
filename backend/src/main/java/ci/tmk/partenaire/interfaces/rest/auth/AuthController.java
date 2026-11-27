package ci.tmk.partenaire.interfaces.rest.auth;

import ci.tmk.partenaire.application.usecases.auth.ConnecterParTelephoneUseCase;
import ci.tmk.partenaire.application.usecases.auth.ConnecterUseCase;
import ci.tmk.partenaire.application.usecases.auth.DeconnecterUseCase;
import ci.tmk.partenaire.application.usecases.auth.DefinirMotDePasseUseCase;
import ci.tmk.partenaire.application.usecases.auth.DemanderCodeOtpUseCase;
import ci.tmk.partenaire.application.usecases.auth.DemanderReinitialisationUseCase;
import ci.tmk.partenaire.application.usecases.auth.RafraichirJetonsUseCase;
import ci.tmk.partenaire.application.usecases.auth.VerifierCodeOtpUseCase;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.ConnexionTelephoneRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.ConnexionRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.DemandeCodeRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.MotDePasseRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.RafraichissementRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.ReinitialisationRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.request.VerificationCodeRequest;
import ci.tmk.partenaire.interfaces.rest.auth.dto.response.JetonsResponse;
import ci.tmk.partenaire.interfaces.rest.auth.mapper.AuthRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
    private final DemanderCodeOtpUseCase demandeCode;
    private final VerifierCodeOtpUseCase verificationCode;
    private final RafraichirJetonsUseCase rafraichissement;
    private final DeconnecterUseCase deconnexion;
    private final DefinirMotDePasseUseCase motDePasse;
    private final DemanderReinitialisationUseCase reinitialisation;

    AuthController(ConnecterUseCase connexion, ConnecterParTelephoneUseCase connexionTelephone,
                   DemanderCodeOtpUseCase demandeCode,
                   VerifierCodeOtpUseCase verificationCode, RafraichirJetonsUseCase rafraichissement,
                   DeconnecterUseCase deconnexion, DefinirMotDePasseUseCase motDePasse,
                   DemanderReinitialisationUseCase reinitialisation) {
        this.connexion = connexion;
        this.connexionTelephone = connexionTelephone;
        this.demandeCode = demandeCode;
        this.verificationCode = verificationCode;
        this.rafraichissement = rafraichissement;
        this.deconnexion = deconnexion;
        this.motDePasse = motDePasse;
        this.reinitialisation = reinitialisation;
    }

    @PostMapping("/connexion")
    @Operation(summary = "Connexion par identifiant (nom, courriel ou téléphone) et mot de passe")
    JetonsResponse connecter(@Valid @RequestBody ConnexionRequest corps) {
        return AuthRestMapper.versReponse(connexion.executer(corps.identifiant(), corps.motDePasse()));
    }

    @PostMapping
    @Operation(summary = "Première connexion d'un chauffeur ou d'un prospecteur sur un appareil, par son numéro (ADR 0015)",
            description = "Le numéro doit être celui d'un chauffeur actif du parc (base locale, sinon Fleet API) ou "
                    + "d'un prospecteur actif. Les jetons servent à choisir le code d'accès de l'appareil.")
    JetonsResponse connecterParTelephone(@Valid @RequestBody ConnexionTelephoneRequest corps) {
        return AuthRestMapper.versReponse(connexionTelephone.executer(corps.telephone()));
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

    @PostMapping("/deconnexion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Fermer la session Keycloak")
    void deconnecter(@Valid @RequestBody RafraichissementRequest corps) {
        deconnexion.executer(corps.jetonRafraichissement());
    }

    @PostMapping("/mot-de-passe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Choisir un mot de passe (utilisateur connecté), pour se connecter ensuite sans code")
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
