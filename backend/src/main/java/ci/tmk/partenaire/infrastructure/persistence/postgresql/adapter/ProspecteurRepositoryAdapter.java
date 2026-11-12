package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ProspecteurRepositoryAdapter implements ProspecteurRepository {

    private final JdbcClient jdbc;

    ProspecteurRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void inserer(Prospecteur p) {
        jdbc.sql("""
                        INSERT INTO prospecteur (id, nom, telephone, superviseur_id, statut, type, cree_le)
                        VALUES (:id, :nom, :tel, :sup, :statut, :type, :cree)
                        """)
                .param("id", p.id()).param("nom", p.nom()).param("tel", p.telephone()).param("sup", p.superviseurId())
                .param("statut", p.statut()).param("type", p.type()).param("cree", Timestamp.from(p.creeLe()))
                .update();
    }

    @Override
    public Optional<Prospecteur> findById(UUID id) {
        return jdbc.sql("SELECT * FROM prospecteur WHERE id = :id").param("id", id).query(this::lire).optional();
    }

    @Override
    public Optional<Prospecteur> findByTelephone(String telephone) {
        return jdbc.sql("SELECT * FROM prospecteur WHERE telephone = :tel").param("tel", telephone)
                .query(this::lire).optional();
    }

    @Override
    public List<Prospecteur> findAll() {
        return jdbc.sql("SELECT * FROM prospecteur ORDER BY nom").query(this::lire).list();
    }

    @Override
    public List<UUID> avecChauffeursApportes() {
        return jdbc.sql("""
                        SELECT DISTINCT prospecteur_id FROM inscription_prospect
                         WHERE statut IN ('CREEE', 'FRAUDE') AND chauffeur_id IS NOT NULL
                        """)
                .query(UUID.class).list();
    }

    private Prospecteur lire(ResultSet rs, int ligne) throws SQLException {
        return new Prospecteur(rs.getObject("id", UUID.class), rs.getString("nom"), rs.getString("telephone"),
                rs.getObject("superviseur_id", UUID.class), rs.getString("statut"), rs.getString("type"),
                rs.getTimestamp("cree_le").toInstant());
    }
}
