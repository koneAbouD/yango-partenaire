package ci.tmk.partenaire.application.usecases.prospection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.ContenuDocument;
import ci.tmk.partenaire.application.domain.prospection.DocumentInscription;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.prospection.TypeDocument;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.stockage.StockageDocuments;
import org.springframework.transaction.annotation.Transactional;

/** Photos d'un dossier : ajout par le prospecteur (avant validation), consultation par le valideur. */
public class GererDocumentsInscriptionUseCase {

    private static final Set<String> FORMATS = Set.of("image/jpeg", "image/png", "image/webp");

    private final InscriptionRepository inscriptions;
    private final StockageDocuments stockage;
    private final AuditRepository audit;
    private final ParametresProspection conf;

    public GererDocumentsInscriptionUseCase(InscriptionRepository inscriptions, StockageDocuments stockage,
                                            AuditRepository audit, ParametresProspection conf) {
        this.inscriptions = inscriptions;
        this.stockage = stockage;
        this.audit = audit;
        this.conf = conf;
    }

    /** Remplace le document du même type s'il existe déjà. */
    @Transactional
    public DocumentInscription ajouter(UUID prospecteurId, UUID inscriptionId, TypeDocument type, byte[] octets,
                                       String contentType, BigDecimal latitude, BigDecimal longitude, Instant prisLe) {
        InscriptionProspect inscription = inscriptions.findByIdPourMiseAJour(inscriptionId)
                .filter(i -> i.prospecteurId().equals(prospecteurId))
                .orElseThrow(() -> new RessourceIntrouvableException("Inscription", inscriptionId));
        if (inscription.statut() != StatutInscription.SOUMISE) {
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
        return inscriptions.findById(inscriptionId).orElseThrow().documents().stream()
                .filter(d -> d.type() == type).findFirst().orElseThrow();
    }

    @Transactional
    public ContenuDocument lire(UUID inscriptionId, UUID documentId, String par) {
        DocumentInscription document = inscriptions.document(inscriptionId, documentId)
                .orElseThrow(() -> new RessourceIntrouvableException("Document", documentId));
        audit.tracer(par, "DOCUMENT_CONSULTE", "inscription:" + inscriptionId, null, java.util.Map.of("type", document.type()));
        return new ContenuDocument(document, stockage.lire(document.cleStockage()));
    }
}
