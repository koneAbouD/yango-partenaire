package ci.tmk.partenaire.application.ports.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.DocumentInscription;
import ci.tmk.partenaire.application.domain.prospection.IdentiteChiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.NouvelleInscription;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;

public interface InscriptionRepository {

    void inserer(UUID prospecteurId, NouvelleInscription inscription, IdentiteChiffree identite, List<String> signaux);

    Optional<InscriptionProspect> findById(UUID id);

    Optional<InscriptionProspect> findByIdPourMiseAJour(UUID id);

    Optional<InscriptionProspect> findByOperationYangoPourMiseAJour(UUID operationId);

    Optional<IdentiteChiffree> identite(UUID id);

    List<InscriptionProspect> findByProspecteur(UUID prospecteurId, int limite);

    List<InscriptionProspect> rechercher(StatutInscription statut, int limite);

    /**
     * Met à jour des colonnes ({@code colonne → valeur}) ; les {@link Instant} sont convertis en horodatage.
     */
    void mettreAJour(UUID id, Map<String, Object> colonnes);

    /** Dossier vivant (non rejeté) portant l'une de ces empreintes. */
    Optional<UUID> dossierVivantAvecEmpreinte(String empreinteTelephone, String empreintePermis, String empreintePiece);

    long compterDepuis(UUID prospecteurId, Instant depuis);

    boolean appareilUtiliseParUnAutre(String appareilId, UUID prospecteurId);

    long compterProches(BigDecimal latitude, BigDecimal longitude, BigDecimal ecartDegres, Instant depuis);

    void enregistrerDocument(DocumentInscription document);

    Optional<DocumentInscription> document(UUID inscriptionId, UUID documentId);
}
