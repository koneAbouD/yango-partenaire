package ci.tmk.partenaire.application.ports.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.credit.Remboursement;

public interface RemboursementRepository {

    void inserer(UUID id, UUID chauffeurId, long montant, CanalRemboursement canal, String reference, String par,
                 UUID retenueId, String cleIdempotence);

    Optional<Remboursement> findById(UUID id);

    Optional<Remboursement> findByCleIdempotence(String cle);

    List<Remboursement> findByChauffeur(UUID chauffeurId, int limite);
}
