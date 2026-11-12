package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import ci.tmk.partenaire.application.domain.prospection.BaremeProspection;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.BaremeRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class BaremeRepositoryAdapter implements BaremeRepository {

    private final JdbcClient jdbc;
    private final ObjectMapper objectMapper;

    BaremeRepositoryAdapter(JdbcClient jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public BaremeProspection enVigueurA(Instant date) {
        return jdbc.sql("SELECT * FROM bareme_prospection WHERE actif_depuis <= :d ORDER BY actif_depuis DESC LIMIT 1")
                .param("d", Timestamp.from(date)).query(this::lire).optional()
                .or(() -> jdbc.sql("SELECT * FROM bareme_prospection ORDER BY actif_depuis LIMIT 1").query(this::lire).optional())
                .orElseThrow(() -> new ExceptionMetier("BAREME_ABSENT", "Aucun barème de prospection n'est défini"));
    }

    @Override
    public List<BaremeProspection> findAll() {
        return jdbc.sql("SELECT * FROM bareme_prospection ORDER BY version").query(this::lire).list();
    }

    private BaremeProspection lire(ResultSet rs, int ligne) throws SQLException {
        try {
            return new BaremeProspection(rs.getInt("version"), rs.getTimestamp("actif_depuis").toInstant(),
                    rs.getLong("prime_activation"), rs.getInt("seuil_activation_courses"),
                    rs.getInt("delai_activation_jours"), rs.getLong("prime_retention"),
                    rs.getInt("seuil_retention_courses"), rs.getInt("delai_retention_jours"),
                    rs.getBigDecimal("taux_recurrent"), rs.getInt("mois_recurrents"),
                    objectMapper.readValue(rs.getString("paliers"), new TypeReference<List<BaremeProspection.Palier>>() {
                    }),
                    objectMapper.readValue(rs.getString("coefficients_qualite"),
                            new TypeReference<List<BaremeProspection.CoefficientQualite>>() {
                            }),
                    rs.getInt("delai_reactivation_jours"));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Barème illisible", e);
        }
    }
}
