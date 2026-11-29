package ci.tmk.partenaire.application.ports.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeur;
import ci.tmk.partenaire.application.domain.prospection.DocumentInscription;
import ci.tmk.partenaire.application.domain.prospection.IdentiteChiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.NouvelleInscription;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;

public interface InscriptionRepository {

    default void inserer(UUID prospecteurId, NouvelleInscription inscription, IdentiteChiffree identite,
                         List<String> signaux) {
        inserer(prospecteurId, null, inscription, identite, signaux);
    }

    /** {@code saisiPar} : gestionnaire auteur d'un dossier sans prospecteur (ADR 0023). */
    void inserer(UUID prospecteurId, String saisiPar, NouvelleInscription inscription, IdentiteChiffree identite,
                 List<String> signaux);

    Optional<InscriptionProspect> findById(UUID id);

    Optional<InscriptionProspect> findByIdPourMiseAJour(UUID id);

    Optional<InscriptionProspect> findByOperationYangoPourMiseAJour(UUID operationId);

    Optional<IdentiteChiffree> identite(UUID id);

    /** Dossier qui a créé ce chauffeur chez Yango, s'il y en a un (le plus récent). */
    Optional<InscriptionProspect> findByChauffeur(UUID chauffeurId);

    /**
     * Remplace l'identité du dossier (ADR 0026) : noms, permis, dates et données chiffrées avec leurs empreintes.
     * {@code identite.permisPays} {@code null} garde le pays actuel.
     */
    void modifierIdentite(UUID id, IdentiteChauffeur identite, IdentiteChiffree chiffree);

    List<InscriptionProspect> findByProspecteur(UUID prospecteurId, int limite);

    /**
     * Dossiers dont le statut est l'un de {@code statuts} (tous si vide) : la file de validation seule ({@code SOUMISE})
     * du plus ancien au plus récent, sinon du plus récent au plus ancien.
     */
    List<InscriptionProspect> rechercher(Set<StatutInscription> statuts, int limite);

    /**
     * Met à jour des colonnes ({@code colonne → valeur}) ; les {@link Instant} sont convertis en horodatage.
     */
    void mettreAJour(UUID id, Map<String, Object> colonnes);

    /** Dossier vivant (non rejeté) portant l'une de ces empreintes. */
    Optional<UUID> dossierVivantAvecEmpreinte(String empreinteTelephone, String empreintePermis, String empreintePiece);

    /** Autre dossier vivant que {@code sauf} portant l'une de ces empreintes ; une empreinte {@code null} est ignorée. */
    Optional<UUID> autreDossierVivant(String empreinteTelephone, String empreintePermis, UUID sauf);

    long compterDepuis(UUID prospecteurId, Instant depuis);

    boolean appareilUtiliseParUnAutre(String appareilId, UUID prospecteurId);

    long compterProches(BigDecimal latitude, BigDecimal longitude, BigDecimal ecartDegres, Instant depuis);

    void enregistrerDocument(DocumentInscription document);

    Optional<DocumentInscription> document(UUID inscriptionId, UUID documentId);
}
