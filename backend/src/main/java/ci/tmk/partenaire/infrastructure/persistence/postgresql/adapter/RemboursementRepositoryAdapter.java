package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.credit.Remboursement;
import ci.tmk.partenaire.application.ports.persistence.RemboursementRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RemboursementRepositoryAdapter implements RemboursementRepository {

    private final JdbcClient jdbc;

    RemboursementRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void inserer(UUID id, UUID chauffeurId, long montant, CanalRemboursement canal, String reference, String par,
                        UUID retenueId, String cleIdempotence) {
        jdbc.sql("""
                        INSERT INTO remboursement (id, chauffeur_id, montant, canal, reference, encaisse_par, retenue_id,
                            cle_idempotence)
                        VALUES (:id, :chauffeur, :montant, :canal, :ref, :par, :retenue, :cle)
                        """)
                .param("id", id).param("chauffeur", chauffeurId).param("montant", montant)
                .param("canal", canal.name()).param("ref", reference).param("par", par)
                .param("retenue", retenueId).param("cle", cleIdempotence)
                .update();
    }

    @Override
    public Optional<Remboursement> findById(UUID id) {
        return jdbc.sql("SELECT * FROM remboursement WHERE id = :id").param("id", id)
                .query(LectureSql::remboursement).optional();
    }

    @Override
    public Optional<Remboursement> findByCleIdempotence(String cle) {
        return jdbc.sql("SELECT * FROM remboursement WHERE cle_idempotence = :cle").param("cle", cle)
                .query(LectureSql::remboursement).optional();
    }

    @Override
    public List<Remboursement> findByChauffeur(UUID chauffeurId, int limite) {
        return jdbc.sql("SELECT * FROM remboursement WHERE chauffeur_id = :c ORDER BY date DESC LIMIT :l")
                .param("c", chauffeurId).param("l", limite)
                .query(LectureSql::remboursement).list();
    }
}
