package ci.tmk.partenaire.fidelite.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;

import ci.tmk.partenaire.commun.RessourceIntrouvableException;
import ci.tmk.partenaire.fidelite.NiveauxFidelite;
import ci.tmk.partenaire.fidelite.ParametresNiveau;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NiveauxFideliteImpl implements NiveauxFidelite {

    private final JdbcClient jdbc;

    NiveauxFideliteImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public ParametresNiveau parametres(String code) {
        return jdbc.sql("SELECT * FROM niveau_fidelite WHERE code = :code")
                .param("code", code)
                .query(NiveauxFideliteImpl::lire).optional()
                .orElseThrow(() -> new RessourceIntrouvableException("Niveau de fidélité", code));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParametresNiveau> tous() {
        return jdbc.sql("SELECT * FROM niveau_fidelite ORDER BY ordre").query(NiveauxFideliteImpl::lire).list();
    }

    private static ParametresNiveau lire(ResultSet rs, int ligne) throws SQLException {
        return new ParametresNiveau(rs.getString("code"), rs.getInt("ordre"), rs.getString("libelle"),
                rs.getInt("seuil_courses"), rs.getLong("plafond_credit"), Duration.ofHours(rs.getInt("delai_heures")),
                rs.getInt("nombre_versements"), rs.getBoolean("validation_auto"),
                rs.getBigDecimal("multiplicateur_points"), rs.getString("work_rule_id"));
    }
}
