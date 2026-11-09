package ci.tmk.partenaire.credit.internal;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RetenueRepository {

    record Retenue(UUID id, UUID chauffeurId, long montant, String statut) {
    }

    private final JdbcClient jdbc;

    RetenueRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void inserer(UUID id, UUID chauffeurId, long montant, long solde, long soldeBloque, long plancher, UUID operation) {
        jdbc.sql("""
                        INSERT INTO retenue (id, chauffeur_id, montant, solde_constate, solde_bloque, plancher,
                            operation_yango_id, statut)
                        VALUES (:id, :chauffeur, :montant, :solde, :bloque, :plancher, :op, 'EN_COURS')
                        """)
                .param("id", id).param("chauffeur", chauffeurId).param("montant", montant).param("solde", solde)
                .param("bloque", soldeBloque).param("plancher", plancher).param("op", operation)
                .update();
    }

    Optional<Retenue> verrouillerParOperation(UUID operationId) {
        return jdbc.sql("SELECT id, chauffeur_id, montant, statut FROM retenue WHERE operation_yango_id = :op FOR UPDATE")
                .param("op", operationId)
                .query((rs, i) -> new Retenue(rs.getObject("id", UUID.class), rs.getObject("chauffeur_id", UUID.class),
                        rs.getLong("montant"), rs.getString("statut")))
                .optional();
    }

    boolean enCours(UUID chauffeurId) {
        return jdbc.sql("SELECT count(*) > 0 FROM retenue WHERE chauffeur_id = :c AND statut = 'EN_COURS'")
                .param("c", chauffeurId).query(Boolean.class).single();
    }

    void terminer(UUID id, String statut, String motif) {
        jdbc.sql("UPDATE retenue SET statut = :statut, motif_echec = :motif, terminee_le = now() WHERE id = :id")
                .param("id", id).param("statut", statut).param("motif", motif).update();
    }
}
