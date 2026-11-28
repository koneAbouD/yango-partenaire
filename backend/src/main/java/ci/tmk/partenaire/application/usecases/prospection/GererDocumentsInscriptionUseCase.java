package ci.tmk.partenaire.application.usecases.prospection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.ContenuDocument;
import ci.tmk.partenaire.application.domain.prospection.DocumentInscription;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.prospection.TypeDocument;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.ports.stockage.StockageDocuments;
import org.springframework.transaction.annotation.Transactional;

/** Photos d'un dossier : ajout par le prospecteur (avant validation), consultation par le valideur. */
public class GererDocumentsInscriptionUseCase {

    private static final Set<String> FORMATS = Set.of("image/jpeg", "image/png", "image/webp");

    private final InscriptionRepository inscriptions;
    private final StockageDocuments stockage;
    private final AuditRepository audit;
    private final ParametresProspection conf;
    private final ProspecteurRepository prospecteurs;
    private final ValiderInscriptionUseCase validation;

    public GererDocumentsInscriptionUseCase(InscriptionRepository inscriptions, StockageDocuments stockage,
                                            AuditRepository audit, ParametresProspection conf,
                                            ProspecteurRepository prospecteurs, ValiderInscriptionUseCase validation) {
        this.inscriptions = inscriptions;
        this.stockage = stockage;
        this.audit = audit;
        this.conf = conf;
        this.prospecteurs = prospecteurs;
        this.validation = validation;
    }

    /** Statuts où une photo facultative manquante peut encore être ajoutée (dossier validé d'office, ADR 0025). */
    private static final Set<StatutInscription> COMPLEMENT_POSSIBLE = Set.of(StatutInscription.VALIDEE,
            StatutInscription.CREATION_EN_COURS, StatutInscription.CREEE);

    /** Remplace le document du même type s'il existe déjà. */
    @Transactional
    public DocumentInscription ajouter(UUID prospecteurId, UUID inscriptionId, TypeDocument type, byte[] octets,
                                       String contentType, BigDecimal latitude, BigDecimal longitude, Instant prisLe) {
        InscriptionProspect inscription = inscriptions.findByIdPourMiseAJour(inscriptionId)
                .filter(i -> prospecteurId.equals(i.prospecteurId()))
                .orElseThrow(() -> new RessourceIntrouvableException("Inscription", inscriptionId));
        // Validé d'office dès la photo du permis, un dossier peut encore recevoir une photo facultative qu'il n'a
        // pas ; jamais en remplacer une.
        boolean complement = COMPLEMENT_POSSIBLE.contains(inscription.statut())
                && !TypeDocument.OBLIGATOIRES.contains(type)
                && inscription.documents().stream().noneMatch(d -> d.type() == type);
        if (inscription.statut() != StatutInscription.SOUMISE && !complement) {
            throw new ExceptionMetier("DOSSIER_FIGE", "Le dossier n'est plus modifiable (" + inscription.statut() + ")");
        }
        if (octets.length == 0 || octets.length > conf.tailleMaxDocumentOctets()) {
            throw new ExceptionMetier("DOCUMENT_INVALIDE", "Photo vide ou trop volumineuse");
        }
        if (!FORMATS.contains(contentType)) {
            throw new ExceptionMetier("DOCUMENT_INVALIDE", "Format accepté : JPEG, PNG ou WebP");
        }
        if (latitude == null || longitude == null || prisLe == null) {
            throw new ExceptionMetier("DOCUMENT_NON_GEOLOCALISE", "La photo doit être géolocalisée et horodatée");
        }
        String cle = "inscriptions/" + inscriptionId + "/" + type.name().toLowerCase() + "-" + UUID.randomUUID();
        stockage.enregistrer(cle, octets);
        DocumentInscription document = new DocumentInscription(UUID.randomUUID(), inscriptionId, type, cle, contentType,
                octets.length, latitude, longitude, prisLe);
        inscriptions.enregistrerDocument(document);
        InscriptionProspect apres = inscriptions.findById(inscriptionId).orElseThrow();
        validerDOfficeSiPossible(apres, prospecteurId);
        return apres.documents().stream().filter(d -> d.type() == type).findFirst().orElseThrow();
    }

    /**
     * Prospecteur autorisé à créer sans validation (ADR 0025) : dès que les pièces obligatoires sont là et qu'aucun
     * signal anti-fraude n'a été levé, le dossier est validé et part à la création chez Yango.
     */
    private void validerDOfficeSiPossible(InscriptionProspect i, UUID prospecteurId) {
        if (i.statut() != StatutInscription.SOUMISE || !i.signauxFraude().isEmpty()) {
            return;
        }
        boolean complet = i.documents().stream().map(DocumentInscription::type).toList()
                .containsAll(TypeDocument.OBLIGATOIRES);
        if (complet && prospecteurs.findById(prospecteurId).map(Prospecteur::creationDirecte).orElse(false)) {
            validation.valider(i.id(), "creation-directe:" + prospecteurId);
        }
    }

    @Transactional
    public ContenuDocument lire(UUID inscriptionId, UUID documentId, String par) {
        DocumentInscription document = inscriptions.document(inscriptionId, documentId)
                .orElseThrow(() -> new RessourceIntrouvableException("Document", documentId));
        audit.tracer(par, "DOCUMENT_CONSULTE", "inscription:" + inscriptionId, null, java.util.Map.of("type", document.type()));
        return new ContenuDocument(document, stockage.lire(document.cleStockage()));
    }
}
