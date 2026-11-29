package ci.tmk.partenaire.interfaces.rest.prospection;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.usecases.chauffeur.ModifierChauffeurUseCase;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request.ModificationChauffeurRequest;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.prospection.TypeDocument;
import ci.tmk.partenaire.application.usecases.prospection.DeclarerFraudeUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GererDocumentsInscriptionUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GetInscriptionsUseCase;
import ci.tmk.partenaire.application.usecases.prospection.InscrireChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.prospection.ValiderInscriptionUseCase;
import ci.tmk.partenaire.interfaces.rest.common.MotifRequest;
import ci.tmk.partenaire.interfaces.rest.common.ProspecteurConnecte;
import ci.tmk.partenaire.interfaces.rest.common.UtilisateurCourant;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.DecisionInscriptionRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.request.InscriptionRequest;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.DocumentResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.IdentiteResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.dto.response.InscriptionResponse;
import ci.tmk.partenaire.interfaces.rest.prospection.mapper.ProspectionRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/prospects")
@Tag(name = "Inscriptions", description = "Dossiers des chauffeurs inscrits par les prospecteurs")
class InscriptionController {

    private final InscrireChauffeurUseCase inscrire;
    private final GererDocumentsInscriptionUseCase documents;
    private final GetInscriptionsUseCase lecture;
    private final ValiderInscriptionUseCase validation;
    private final DeclarerFraudeUseCase fraude;
    private final ProspecteurConnecte prospecteurConnecte;
    private final ModifierChauffeurUseCase modification;

    InscriptionController(InscrireChauffeurUseCase inscrire, GererDocumentsInscriptionUseCase documents,
                          GetInscriptionsUseCase lecture, ValiderInscriptionUseCase validation,
                          DeclarerFraudeUseCase fraude, ProspecteurConnecte prospecteurConnecte,
                          ModifierChauffeurUseCase modification) {
        this.inscrire = inscrire;
        this.documents = documents;
        this.lecture = lecture;
        this.validation = validation;
        this.fraude = fraude;
        this.prospecteurConnecte = prospecteurConnecte;
        this.modification = modification;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Inscrire un chauffeur (idempotent sur l'identifiant généré par l'application)")
    InscriptionResponse inscrire(@Valid @RequestBody InscriptionRequest corps) {
        return ProspectionRestMapper.versReponse(
                inscrire.executer(prospecteurConnecte.id(), ProspectionRestMapper.versDomaine(corps)));
    }

    @PostMapping(path = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('PROSPECTEUR')")
    @Operation(summary = "Ajouter une photo géolocalisée au dossier (remplace celle du même type)")
    DocumentResponse ajouterDocument(@PathVariable UUID id, @RequestParam TypeDocument type,
                                     @RequestParam("fichier") MultipartFile fichier,
                                     @RequestParam BigDecimal latitude, @RequestParam BigDecimal longitude,
                                     @RequestParam Instant prisLe) throws IOException {
        return ProspectionRestMapper.versReponse(documents.ajouter(prospecteurConnecte.id(), id, type,
                fichier.getBytes(), fichier.getContentType(), latitude, longitude, prisLe));
    }

    @GetMapping("/mes-inscriptions")
    @PreAuthorize("hasRole('PROSPECTEUR')")
    List<InscriptionResponse> mesInscriptions() {
        return ProspectionRestMapper.versReponses(lecture.duProspecteur(prospecteurConnecte.id()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'SUPERVISEUR', 'ADMIN')")
    @Operation(summary = "Dossiers par statut, un ou plusieurs (statut=CREATION_EN_COURS,CREEE) ; tous sans filtre."
            + " File de validation (statut=SOUMISE) du plus ancien au plus récent, sinon du plus récent")
    List<InscriptionResponse> lister(@RequestParam(required = false) Set<StatutInscription> statut,
                                     @RequestParam(defaultValue = "200") int limite) {
        return ProspectionRestMapper.versReponses(lecture.rechercher(statut, limite));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'SUPERVISEUR', 'ADMIN')")
    InscriptionResponse lire(@PathVariable UUID id) {
        return ProspectionRestMapper.versReponse(lecture.parId(id));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Corriger l'identité du chauffeur d'un dossier, sans délai ; chez Yango si le profil est créé (ADR 0026)")
    InscriptionResponse modifier(@PathVariable UUID id, @Valid @RequestBody ModificationChauffeurRequest corps) {
        return ProspectionRestMapper.versReponse(
                modification.dossierParGestion(id, corps.versDomaine(), UtilisateurCourant.identifiant()));
    }

    @GetMapping("/{id}/identite")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'SUPERVISEUR', 'ADMIN')")
    @Operation(summary = "Téléphone, permis et pièce en clair (consultation tracée)")
    IdentiteResponse identite(@PathVariable UUID id) {
        return ProspectionRestMapper.versReponse(lecture.identite(id, UtilisateurCourant.identifiant()));
    }

    @GetMapping("/{id}/documents/{documentId}")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'SUPERVISEUR', 'ADMIN')")
    ResponseEntity<byte[]> document(@PathVariable UUID id, @PathVariable UUID documentId) {
        var contenu = documents.lire(id, documentId, UtilisateurCourant.identifiant());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contenu.document().contentType()))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(contenu.octets());
    }

    @PostMapping("/{id}/validation")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'SUPERVISEUR', 'ADMIN')")
    @Operation(summary = "Valider (déclenche la création du profil Yango) ou rejeter un dossier")
    InscriptionResponse decider(@PathVariable UUID id, @Valid @RequestBody DecisionInscriptionRequest corps) {
        String par = UtilisateurCourant.identifiant();
        return ProspectionRestMapper.versReponse(corps.decision() == DecisionInscriptionRequest.Decision.VALIDER
                ? validation.valider(id, par) : validation.rejeter(id, corps.motif(), par));
    }

    @PostMapping("/{id}/fraude")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Déclarer un chauffeur frauduleux (primes reprises au relevé suivant)")
    InscriptionResponse fraude(@PathVariable UUID id, @Valid @RequestBody MotifRequest corps) {
        return ProspectionRestMapper.versReponse(fraude.executer(id, corps.motif(), UtilisateurCourant.identifiant()));
    }
}
