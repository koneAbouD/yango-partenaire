package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.MouvementPoints;
import ci.tmk.partenaire.application.ports.persistence.PointsRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PointsRepositoryAdapter implements PointsRepository {

    private final JdbcClient jdbc;

    PointsRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean enregistrer(UUID chauffeurId, int points, String motif, String ref) {
        return jdbc.sql("""
                        INSERT INTO mouvement_points (id, chauffeur_id, points, motif, ref)
                        VALUES (:id, :c, :points, :motif, :ref) ON CONFLICT (ref) DO NOTHING
                        """)
                .param("id", UUID.randomUUID()).param("c", chauffeurId).param("points", points)
                .param("motif", motif).param("ref", ref).update() == 1;
    }

    @Override
    public int solde(UUID chauffeurId) {
        return jdbc.sql("SELECT COALESCE(SUM(points), 0) FROM mouvement_points WHERE chauffeur_id = :c")
                .param("c", chauffeurId).query(Integer.class).single();
    }

    @Override
    public int soldeVerrouille(UUID chauffeurId) {
        jdbc.sql("SELECT id FROM chauffeur WHERE id = :c FOR UPDATE").param("c", chauffeurId).query(UUID.class).list();
        return solde(chauffeurId);
    }

    @Override
    public List<MouvementPoints> historique(UUID chauffeurId, int limite) {
        return jdbc.sql("""
                        SELECT points, motif, cree_le FROM mouvement_points WHERE chauffeur_id = :c
                         ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("c", chauffeurId).param("limite", limite)
                .query((rs, i) -> new MouvementPoints(rs.getInt("points"), rs.getString("motif"),
                        LectureSql.instant(rs, "cree_le"))).list();
    }
}
