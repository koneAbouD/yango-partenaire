package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.StatutOperationYango;

/** Outbox des écritures Yango. */
public interface OperationYangoRepository {

    /** Insertion idempotente : si le jeton existe déjà, rien n'est créé. */
    boolean inserer(OperationYango operation);

    Optional<OperationYango> findById(UUID id);

    Optional<OperationYango> findByIdPourMiseAJour(UUID id);

    Optional<OperationYango> findByJeton(String jeton);

    List<OperationYango> aTraiter(StatutOperationYango statut, Instant maintenant, int limite);

    List<OperationYango> parStatuts(List<StatutOperationYango> statuts, int limite);

    List<OperationYango> alertesEnCours(int limite);

    void enregistrerEnvoiEnCours(UUID id, String yangoId, int version, Instant prochaineVerification);

    void enregistrerVerification(UUID id, int verifications, Instant prochaine, boolean alerte, String erreur);

    void enregistrerRenvoi(UUID id, int tentatives, Instant prochaine, boolean alerte, String erreur);

    void terminer(UUID id, StatutOperationYango statut, String yangoId, Integer version, String erreur,
                  String referenceManuelle);

    void passerEnSaisieManuelle(UUID id);

    void relancer(UUID id, int relances, String nouveauJeton);
}
