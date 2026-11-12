package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.DefinitionRegle;
import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne;
import ci.tmk.partenaire.application.ports.persistence.PromotionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PromotionRepositoryAdapter implements PromotionRepository {

    private final JdbcClient jdbc;
    private final ObjectMapper mapper;

    PromotionRepositoryAdapter(JdbcClient jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public List<RegleCampagne> findAll() {
        return jdbc.sql("SELECT * FROM regle_promotion ORDER BY actif DESC, cree_le DESC").query(this::lire).list();
    }

    @Override
    public List<RegleCampagne> actives() {
        return jdbc.sql("SELECT * FROM regle_promotion WHERE actif").query(this::lire).list();
    }

    @Override
    public Optional<RegleCampagne> findById(UUID id) {
        return jdbc.sql("SELECT * FROM regle_promotion WHERE id = :id").param("id", id).query(this::lire).optional();
    }

    @Override
    public boolean codeExiste(String code) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM regle_promotion WHERE code = :code)").param("code", code)
                .query(Boolean.class).single();
    }

    @Override
    public void inserer(RegleCampagne r, String definitionJson, String creePar) {
        jdbc.sql("""
                        INSERT INTO regle_promotion (id, code, libelle, definition, budget_max, actif, cree_par)
                        VALUES (:id, :code, :libelle, CAST(:definition AS jsonb), :budget, :actif, :par)
                        """)
                .param("id", r.id()).param("code", r.code()).param("libelle", r.libelle())
                .param("definition", definitionJson).param("budget", r.budgetMax()).param("actif", r.actif())
                .param("par", creePar).update();
    }

    @Override
    public void modifier(RegleCampagne r, String definitionJson) {
        jdbc.sql("""
                        UPDATE regle_promotion SET libelle = :libelle, definition = CAST(:definition AS jsonb),
                               budget_max = :budget, maj_le = now()
                         WHERE id = :id
                        """)
                .param("id", r.id()).param("libelle", r.libelle()).param("definition", definitionJson)
                .param("budget", r.budgetMax()).update();
    }

    @Override
    public void activer(UUID id, boolean actif) {
        jdbc.sql("UPDATE regle_promotion SET actif = :actif, maj_le = now() WHERE id = :id")
                .param("id", id).param("actif", actif).update();
    }

    @Override
    public boolean consommerBudget(UUID id, long montant) {
        return jdbc.sql("""
                        UPDATE regle_promotion SET budget_consomme = budget_consomme + :m
                         WHERE id = :id AND (budget_max IS NULL OR budget_consomme + :m <= budget_max)
                        """)
                .param("id", id).param("m", montant).update() == 1;
    }

    @Override
    public void libererBudget(UUID id, long montant) {
        jdbc.sql("UPDATE regle_promotion SET budget_consomme = GREATEST(budget_consomme - :m, 0) WHERE id = :id")
                .param("id", id).param("m", montant).update();
    }

    @Override
    public boolean dejaEvaluee(UUID regleId, String periode) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM evaluation_promotion WHERE regle_id = :r AND periode = :p)")
                .param("r", regleId).param("p", periode).query(Boolean.class).single();
    }

    @Override
    public void enregistrerEvaluation(UUID regleId, String periode, int attribuees) {
        jdbc.sql("""
                        INSERT INTO evaluation_promotion (regle_id, periode, attribuees) VALUES (:r, :p, :n)
                        ON CONFLICT (regle_id, periode) DO UPDATE SET attribuees = evaluation_promotion.attribuees + :n
                        """)
                .param("r", regleId).param("p", periode).param("n", attribuees).update();
    }

    private RegleCampagne lire(ResultSet rs, int ligne) throws SQLException {
        try {
            DefinitionRegle definition = mapper.readValue(rs.getString("definition"), DefinitionRegle.class);
            return definition.regle(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("libelle"),
                    rs.getLong("budget_consomme"), rs.getBoolean("actif"));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Définition illisible pour la règle " + rs.getString("code"), e);
        }
    }
}
