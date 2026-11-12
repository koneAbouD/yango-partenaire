package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.ports.persistence.NiveauFideliteRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class NiveauFideliteRepositoryAdapter implements NiveauFideliteRepository {

    private final JdbcClient jdbc;

    NiveauFideliteRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ParametresNiveau> findByCode(String code) {
        return jdbc.sql("SELECT * FROM niveau_fidelite WHERE code = :code").param("code", code)
                .query(NiveauFideliteRepositoryAdapter::lire).optional();
    }

    @Override
    public List<ParametresNiveau> findAll() {
        return jdbc.sql("SELECT * FROM niveau_fidelite ORDER BY ordre").query(NiveauFideliteRepositoryAdapter::lire).list();
    }

    @Override
    public void modifier(ParametresNiveau n) {
        jdbc.sql("""
                        UPDATE niveau_fidelite SET libelle = :libelle, seuil_courses = :seuil, plafond_credit = :plafond,
                               delai_heures = :delai, nombre_versements = :versements, validation_auto = :auto,
                               multiplicateur_points = :multiplicateur, work_rule_id = :workRule, maj_le = now()
                         WHERE code = :code
                        """)
                .param("code", n.code()).param("libelle", n.libelle()).param("seuil", n.seuilCourses())
                .param("plafond", n.plafondCredit()).param("delai", (int) n.delai().toHours())
                .param("versements", n.nombreVersements()).param("auto", n.validationAuto())
                .param("multiplicateur", n.multiplicateurPoints())
                .param("workRule", n.workRuleId() == null || n.workRuleId().isBlank() ? null : n.workRuleId())
                .update();
    }

    private static ParametresNiveau lire(ResultSet rs, int ligne) throws SQLException {
        return new ParametresNiveau(rs.getString("code"), rs.getInt("ordre"), rs.getString("libelle"),
                rs.getInt("seuil_courses"), rs.getLong("plafond_credit"), Duration.ofHours(rs.getInt("delai_heures")),
                rs.getInt("nombre_versements"), rs.getBoolean("validation_auto"),
                rs.getBigDecimal("multiplicateur_points"), rs.getString("work_rule_id"));
    }
}
