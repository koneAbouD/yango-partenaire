package ci.tmk.partenaire.credit.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.credit.Avance;
import ci.tmk.partenaire.credit.CanalRemboursement;
import ci.tmk.partenaire.credit.Echeance;
import ci.tmk.partenaire.credit.Remboursement;
import ci.tmk.partenaire.credit.StatutAvance;
import ci.tmk.partenaire.credit.StatutEcheance;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AvanceRepository {

    private final JdbcClient jdbc;

    AvanceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void inserer(UUID id, UUID chauffeurId, long montant, String niveau, String par, String cle) {
        jdbc.sql("""
                        INSERT INTO avance (id, chauffeur_id, montant, statut, niveau, demandee_par, cle_idempotence)
                        VALUES (:id, :chauffeur, :montant, 'DEMANDEE', :niveau, :par, :cle)
                        """)
                .param("id", id).param("chauffeur", chauffeurId).param("montant", montant)
                .param("niveau", niveau).param("par", par).param("cle", cle)
                .update();
    }

    Optional<Avance> parId(UUID id) {
        return jdbc.sql("SELECT * FROM avance WHERE id = :id").param("id", id)
                .query(this::lire).optional();
    }

    Optional<Avance> verrouiller(UUID id) {
        return jdbc.sql("SELECT * FROM avance WHERE id = :id FOR UPDATE").param("id", id)
                .query(this::lire).optional();
    }

    Optional<Avance> verrouillerParOperation(UUID operationId) {
        return jdbc.sql("SELECT * FROM avance WHERE operation_yango_id = :op FOR UPDATE").param("op", operationId)
                .query(this::lire).optional();
    }

    Optional<UUID> parCle(String cle) {
        if (cle == null) {
            return Optional.empty();
        }
        return jdbc.sql("SELECT id FROM avance WHERE cle_idempotence = :cle").param("cle", cle)
                .query(UUID.class).optional();
    }

    List<Avance> rechercher(UUID chauffeurId, StatutAvance statut, int limite) {
        StringBuilder sql = new StringBuilder("SELECT * FROM avance WHERE true");
        Map<String, Object> params = new HashMap<>();
        if (chauffeurId != null) {
            sql.append(" AND chauffeur_id = :chauffeur");
            params.put("chauffeur", chauffeurId);
        }
        if (statut != null) {
            sql.append(" AND statut = :statut");
            params.put("statut", statut.name());
        }
        sql.append(" ORDER BY demandee_le DESC LIMIT :limite");
        params.put("limite", limite);
        return jdbc.sql(sql.toString()).params(params).query(this::lire).list();
    }

    void changerStatut(UUID id, StatutAvance statut) {
        jdbc.sql("UPDATE avance SET statut = :statut, maj_le = now() WHERE id = :id")
                .param("statut", statut.name()).param("id", id).update();
    }

    void majChamps(UUID id, String assignations, Map<String, Object> params) {
        Map<String, Object> tous = new HashMap<>(params);
        tous.put("id", id);
        jdbc.sql("UPDATE avance SET " + assignations + ", maj_le = now() WHERE id = :id").params(tous).update();
    }

    void insererEcheance(UUID avanceId, int rang, long montant, Instant date) {
        jdbc.sql("""
                        INSERT INTO echeance (id, avance_id, rang, montant, date_echeance, statut)
                        VALUES (:id, :avance, :rang, :montant, :date, 'EN_ATTENTE')
                        """)
                .param("id", UUID.randomUUID()).param("avance", avanceId).param("rang", rang)
                .param("montant", montant).param("date", Timestamp.from(date))
                .update();
    }

    List<Echeance> echeances(UUID avanceId) {
        return jdbc.sql("SELECT * FROM echeance WHERE avance_id = :avance ORDER BY rang")
                .param("avance", avanceId).query(AvanceRepository::lireEcheance).list();
    }

    /** Échéances ouvertes d'un chauffeur, ordre FIFO, verrouillées. */
    List<Echeance> echeancesOuvertesFifo(UUID chauffeurId) {
        return jdbc.sql("""
                        SELECT e.* FROM echeance e JOIN avance a ON a.id = e.avance_id
                         WHERE a.chauffeur_id = :chauffeur
                           AND e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                           AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')
                         ORDER BY e.date_echeance, a.demandee_le, e.rang
                         FOR UPDATE OF e
                        """)
                .param("chauffeur", chauffeurId).query(AvanceRepository::lireEcheance).list();
    }

    void imputer(UUID remboursementId, UUID echeanceId, long montant) {
        jdbc.sql("INSERT INTO imputation (remboursement_id, echeance_id, montant) VALUES (:r, :e, :m)")
                .param("r", remboursementId).param("e", echeanceId).param("m", montant).update();
        jdbc.sql("""
                        UPDATE echeance
                           SET montant_rembourse = montant_rembourse + :m,
                               statut = CASE
                                   WHEN montant_rembourse + :m = montant THEN 'SOLDEE'
                                   WHEN statut = 'EN_RETARD' THEN 'EN_RETARD'
                                   ELSE 'PARTIELLEMENT_REMBOURSEE' END,
                               soldee_le = CASE WHEN montant_rembourse + :m = montant THEN now() END
                         WHERE id = :e
                        """)
                .param("e", echeanceId).param("m", montant).update();
    }

    void annulerEcheancesOuvertes(UUID avanceId) {
        jdbc.sql("""
                        UPDATE echeance SET statut = 'ANNULEE'
                         WHERE avance_id = :avance AND statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                        """)
                .param("avance", avanceId).update();
    }

    void insererRemboursement(UUID id, UUID chauffeurId, long montant, CanalRemboursement canal, String reference,
                              String par, UUID retenueId, String cle) {
        jdbc.sql("""
                        INSERT INTO remboursement (id, chauffeur_id, montant, canal, reference, encaisse_par, retenue_id,
                            cle_idempotence)
                        VALUES (:id, :chauffeur, :montant, :canal, :ref, :par, :retenue, :cle)
                        """)
                .param("id", id).param("chauffeur", chauffeurId).param("montant", montant)
                .param("canal", canal.name()).param("ref", reference).param("par", par)
                .param("retenue", retenueId).param("cle", cle)
                .update();
    }

    Optional<Remboursement> remboursementParCle(String cle) {
        if (cle == null) {
            return Optional.empty();
        }
        return jdbc.sql("SELECT * FROM remboursement WHERE cle_idempotence = :cle").param("cle", cle)
                .query(AvanceRepository::lireRemboursement).optional();
    }

    Optional<Remboursement> remboursement(UUID id) {
        return jdbc.sql("SELECT * FROM remboursement WHERE id = :id").param("id", id)
                .query(AvanceRepository::lireRemboursement).optional();
    }

    List<Remboursement> remboursements(UUID chauffeurId, int limite) {
        return jdbc.sql("SELECT * FROM remboursement WHERE chauffeur_id = :c ORDER BY date DESC LIMIT :l")
                .param("c", chauffeurId).param("l", limite)
                .query(AvanceRepository::lireRemboursement).list();
    }

    private Avance lire(ResultSet rs, int ligne) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        return new Avance(id, rs.getObject("chauffeur_id", UUID.class), rs.getLong("montant"),
                StatutAvance.valueOf(rs.getString("statut")), rs.getString("niveau"), instant(rs, "date_echeance"),
                rs.getString("demandee_par"), instant(rs, "demandee_le"), rs.getString("premiere_validation_par"),
                rs.getString("valide_par"), instant(rs, "valide_le"), rs.getString("motif_refus"),
                rs.getObject("operation_yango_id", UUID.class), rs.getString("reference_yango"),
                rs.getString("motif_echec"), instant(rs, "debut_le"), instant(rs, "contentieux_le"),
                instant(rs, "contentieux_propose_le"), rs.getString("annulation_demandee_par"),
                rs.getString("annulation_motif"), echeances(id));
    }

    static Echeance lireEcheance(ResultSet rs, int ligne) throws SQLException {
        return new Echeance(rs.getObject("id", UUID.class), rs.getObject("avance_id", UUID.class), rs.getInt("rang"),
                rs.getLong("montant"), rs.getLong("montant_rembourse"), instant(rs, "date_echeance"),
                StatutEcheance.valueOf(rs.getString("statut")), instant(rs, "soldee_le"));
    }

    static Remboursement lireRemboursement(ResultSet rs, int ligne) throws SQLException {
        return new Remboursement(rs.getObject("id", UUID.class), rs.getObject("chauffeur_id", UUID.class),
                rs.getLong("montant"), CanalRemboursement.valueOf(rs.getString("canal")), rs.getString("reference"),
                rs.getString("encaisse_par"), instant(rs, "date"));
    }

    static Instant instant(ResultSet rs, String colonne) throws SQLException {
        Timestamp ts = rs.getTimestamp(colonne);
        return ts == null ? null : ts.toInstant();
    }
}
