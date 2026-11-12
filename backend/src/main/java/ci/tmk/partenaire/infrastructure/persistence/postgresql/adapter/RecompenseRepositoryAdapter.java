package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.domain.fidelite.TypeRecompense;
import ci.tmk.partenaire.application.ports.persistence.RecompenseRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RecompenseRepositoryAdapter implements RecompenseRepository {

    private final JdbcClient jdbc;

    RecompenseRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean inserer(Recompense r) {
        return jdbc.sql("""
                        INSERT INTO recompense (id, chauffeur_id, regle_id, type, periode, periode_debut, periode_fin,
                                                montant, points, cumulable, statut, filleul_id, detail)
                        VALUES (:id, :chauffeur, :regle, :type, :periode, :debut, :fin, :montant, :points, :cumulable,
                                :statut, :filleul, :detail)
                        ON CONFLICT DO NOTHING
                        """)
                .param("id", r.id()).param("chauffeur", r.chauffeurId()).param("regle", r.regleId())
                .param("type", r.type().name()).param("periode", r.periode())
                .param("debut", Date.valueOf(r.periodeDebut())).param("fin", Date.valueOf(r.periodeFin()))
                .param("montant", r.montant()).param("points", r.points()).param("cumulable", r.cumulable())
                .param("statut", r.statut().name()).param("filleul", r.filleulId()).param("detail", r.detail())
                .update() == 1;
    }

    @Override
    public Optional<Recompense> findById(UUID id) {
        return jdbc.sql("SELECT * FROM recompense WHERE id = :id").param("id", id)
                .query(RecompenseRepositoryAdapter::lire).optional();
    }

    @Override
    public Optional<Recompense> verrouiller(UUID id) {
        return jdbc.sql("SELECT * FROM recompense WHERE id = :id FOR UPDATE").param("id", id)
                .query(RecompenseRepositoryAdapter::lire).optional();
    }

    @Override
    public Optional<Recompense> findByOperationYangoPourMiseAJour(UUID operationId) {
        return jdbc.sql("SELECT * FROM recompense WHERE operation_yango_id = :op FOR UPDATE").param("op", operationId)
                .query(RecompenseRepositoryAdapter::lire).optional();
    }

    @Override
    public List<Recompense> rechercher(StatutRecompense statut, UUID chauffeurId, int limite) {
        return jdbc.sql("""
                        SELECT * FROM recompense
                         WHERE (CAST(:statut AS varchar) IS NULL OR statut = :statut)
                           AND (CAST(:chauffeur AS uuid) IS NULL OR chauffeur_id = :chauffeur)
                         ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("statut", statut == null ? null : statut.name()).param("chauffeur", chauffeurId)
                .param("limite", limite).query(RecompenseRepositoryAdapter::lire).list();
    }

    @Override
    public void changerStatut(UUID id, StatutRecompense statut, String par, String motif) {
        jdbc.sql("""
                        UPDATE recompense SET statut = :statut, valide_par = COALESCE(:par, valide_par),
                               motif = COALESCE(:motif, motif)
                         WHERE id = :id
                        """)
                .param("id", id).param("statut", statut.name()).param("par", par).param("motif", motif).update();
    }

    @Override
    public void marquerVersementEnCours(UUID id, UUID operationYangoId) {
        jdbc.sql("UPDATE recompense SET statut = 'VERSEMENT_EN_COURS', operation_yango_id = :op WHERE id = :id")
                .param("id", id).param("op", operationYangoId).update();
    }

    @Override
    public void marquerVersee(UUID id, Instant le) {
        jdbc.sql("UPDATE recompense SET statut = 'VERSEE', versee_le = :le WHERE id = :id")
                .param("id", id).param("le", LectureSql.horodatage(le)).update();
    }

    @Override
    public boolean promotionExclusive(UUID chauffeurId, LocalDate debut, LocalDate fin, boolean toutes) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM recompense
                                        WHERE chauffeur_id = :c AND type = 'PROMOTION'
                                          AND statut NOT IN ('REFUSEE', 'ECHEC')
                                          AND periode_debut <= :fin AND periode_fin >= :debut
                                          AND (:toutes OR NOT cumulable))
                        """)
                .param("c", chauffeurId).param("debut", Date.valueOf(debut)).param("fin", Date.valueOf(fin))
                .param("toutes", toutes).query(Boolean.class).single();
    }

    private static Recompense lire(ResultSet rs, int ligne) throws SQLException {
        return new Recompense(rs.getObject("id", UUID.class), rs.getObject("chauffeur_id", UUID.class),
                rs.getObject("regle_id", UUID.class), TypeRecompense.valueOf(rs.getString("type")),
                rs.getString("periode"), rs.getDate("periode_debut").toLocalDate(),
                rs.getDate("periode_fin").toLocalDate(), rs.getLong("montant"), rs.getInt("points"),
                rs.getBoolean("cumulable"), StatutRecompense.valueOf(rs.getString("statut")),
                rs.getObject("filleul_id", UUID.class), rs.getString("detail"),
                rs.getObject("operation_yango_id", UUID.class), rs.getString("valide_par"), rs.getString("motif"),
                LectureSql.instant(rs, "cree_le"), LectureSql.instant(rs, "versee_le"));
    }
}
