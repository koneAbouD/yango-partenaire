package ci.tmk.partenaire.application.ports.persistence;

import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Retenue;

public interface RetenueRepository {

    void inserer(UUID id, UUID chauffeurId, long montant, long solde, long soldeBloque, long plancher, UUID operation);

    Optional<Retenue> findByOperationYangoPourMiseAJour(UUID operationId);

    boolean existeEnCours(UUID chauffeurId);

    void terminer(UUID id, String statut, String motif);
}
