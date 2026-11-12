package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.AvanceOuverte;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AvanceRepositoryAdapter implements AvanceRepository {

    /** Colonnes modifiables par {@link #mettreAJour} : protège la requête dynamique. */
    private static final Set<String> COLONNES_MODIFIABLES = Set.of("statut", "date_echeance", "premiere_validation_par",
            "valide_par", "valide_le", "motif_refus", "operation_yango_id", "reference_yango", "motif_echec",
            "debut_le", "contentieux_le", "contentieux_propose_le", "annulation_demandee_par", "annulation_motif",
            "annulee_par", "annulee_le");

    private final JdbcClient jdbc;

    AvanceRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void inserer(UUID id, UUID chauffeurId, long montant, String niveau, String par, String cleIdempotence) {
        jdbc.sql("""
                        INSERT INTO avance (id, chauffeur_id, montant, statut, niveau, demandee_par, cle_idempotence)
                        VALUES (:id, :chauffeur, :montant, 'DEMANDEE', :niveau, :par, :cle)
                        """)
                .param("id", id).param("chauffeur", chauffeurId).param("montant", montant)
                .param("niveau", niveau).param("par", par).param("cle", cleIdempotence)
                .update();
    }

    @Override
    public Optional<Avance> findById(UUID id) {
        return jdbc.sql("SELECT * FROM avance WHERE id = :id").param("id", id).query(this::lire).optional();
    }

    @Override
    public Optional<Avance> findByIdPourMiseAJour(UUID id) {
        return jdbc.sql("SELECT * FROM avance WHERE id = :id FOR UPDATE").param("id", id).query(this::lire).optional();
    }

    @Override
    public Optional<Avance> findByOperationYangoPourMiseAJour(UUID operationId) {
        return jdbc.sql("SELECT * FROM avance WHERE operation_yango_id = :op FOR UPDATE").param("op", operationId)
                .query(this::lire).optional();
    }

    @Override
    public Optional<UUID> findIdByCleIdempotence(String cle) {
        return jdbc.sql("SELECT id FROM avance WHERE cle_idempotence = :cle").param("cle", cle)
                .query(UUID.class).optional();
    }

    @Override
    public List<Avance> rechercher(UUID chauffeurId, StatutAvance statut, int limite) {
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

    @Override
    public void changerStatut(UUID id, StatutAvance statut) {
        jdbc.sql("UPDATE avance SET statut = :statut, maj_le = now() WHERE id = :id")
                .param("statut", statut.name()).param("id", id).update();
    }

    @Override
    public void mettreAJour(UUID id, Map<String, Object> colonnes) {
        if (!COLONNES_MODIFIABLES.containsAll(colonnes.keySet())) {
            throw new IllegalArgumentException("Colonne non modifiable : " + colonnes.keySet());
        }
        String assignations = colonnes.keySet().stream().map(c -> c + " = :" + c).collect(Collectors.joining(", "));
        Map<String, Object> params = LectureSql.parametres(colonnes);
        params.put("id", id);
        jdbc.sql("UPDATE avance SET " + assignations + ", maj_le = now() WHERE id = :id").params(params).update();
    }

    @Override
    public void insererEcheance(UUID avanceId, int rang, long montant, Instant date) {
        jdbc.sql("""
                        INSERT INTO echeance (id, avance_id, rang, montant, date_echeance, statut)
                        VALUES (:id, :avance, :rang, :montant, :date, 'EN_ATTENTE')
                        """)
                .param("id", UUID.randomUUID()).param("avance", avanceId).param("rang", rang)
                .param("montant", montant).param("date", Timestamp.from(date))
                .update();
    }

    @Override
    public void annulerEcheancesOuvertes(UUID avanceId) {
        jdbc.sql("""
                        UPDATE echeance SET statut = 'ANNULEE'
                         WHERE avance_id = :avance AND statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                        """)
                .param("avance", avanceId).update();
    }

    @Override
    public boolean aDetteEnContentieux(UUID chauffeurId) {
        return jdbc.sql("SELECT count(*) > 0 FROM avance WHERE chauffeur_id = :id AND statut = 'CONTENTIEUX'")
                .param("id", chauffeurId).query(Boolean.class).single();
    }

    @Override
    public List<AvanceOuverte> avancesOuvertesPourMiseAJour(UUID chauffeurId) {
        return jdbc.sql("""
                        SELECT a.id, a.statut, c.nom, c.prenom FROM avance a JOIN chauffeur c ON c.id = a.chauffeur_id
                         WHERE a.chauffeur_id = :c AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                         FOR UPDATE OF a
                        """)
                .param("c", chauffeurId)
                .query((rs, i) -> new AvanceOuverte(rs.getObject("id", UUID.class),
                        StatutAvance.valueOf(rs.getString("statut")),
                        ((rs.getString("prenom") == null ? "" : rs.getString("prenom") + " ")
                                + (rs.getString("nom") == null ? "" : rs.getString("nom"))).trim()))
                .list();
    }

    @Override
    public void marquerEnRetard(List<UUID> avanceIds) {
        jdbc.sql("""
                        UPDATE avance SET statut = 'EN_RETARD', maj_le = now()
                         WHERE id IN (:ids) AND statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE')
                        """)
                .param("ids", avanceIds).update();
    }

    @Override
    public void marquerContentieuxPropose(UUID avanceId) {
        jdbc.sql("UPDATE avance SET contentieux_propose_le = now() WHERE id = :id AND contentieux_propose_le IS NULL")
                .param("id", avanceId).update();
    }

    @Override
    public void passerEnContentieux(UUID avanceId) {
        jdbc.sql("UPDATE avance SET statut = 'CONTENTIEUX', contentieux_le = now(), maj_le = now() WHERE id = :id")
                .param("id", avanceId).update();
    }

    private Avance lire(ResultSet rs, int ligne) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        return new Avance(id, rs.getObject("chauffeur_id", UUID.class), rs.getLong("montant"),
                StatutAvance.valueOf(rs.getString("statut")), rs.getString("niveau"),
                LectureSql.instant(rs, "date_echeance"), rs.getString("demandee_par"),
                LectureSql.instant(rs, "demandee_le"), rs.getString("premiere_validation_par"),
                rs.getString("valide_par"), LectureSql.instant(rs, "valide_le"), rs.getString("motif_refus"),
                rs.getObject("operation_yango_id", UUID.class), rs.getString("reference_yango"),
                rs.getString("motif_echec"), LectureSql.instant(rs, "debut_le"), LectureSql.instant(rs, "contentieux_le"),
                LectureSql.instant(rs, "contentieux_propose_le"), rs.getString("annulation_demandee_par"),
                rs.getString("annulation_motif"),
                jdbc.sql("SELECT * FROM echeance WHERE avance_id = :avance ORDER BY rang")
                        .param("avance", id).query(LectureSql::echeance).list());
    }
}
