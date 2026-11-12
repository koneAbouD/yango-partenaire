package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.CandidatRetenue;
import ci.tmk.partenaire.application.domain.credit.Echeance;
import ci.tmk.partenaire.application.domain.credit.EcheanceSuivie;
import ci.tmk.partenaire.application.domain.credit.PalierRelance;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.ports.persistence.EcheanceRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class EcheanceRepositoryAdapter implements EcheanceRepository {

    private static final String OUVERTE = "e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')";
    private static final String DETTE_OUVERTE = "a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')";

    private final JdbcClient jdbc;

    EcheanceRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Echeance> ouvertesFifoPourMiseAJour(UUID chauffeurId) {
        return jdbc.sql("SELECT e.* FROM echeance e JOIN avance a ON a.id = e.avance_id"
                        + " WHERE a.chauffeur_id = :chauffeur AND " + OUVERTE + " AND " + DETTE_OUVERTE
                        + " ORDER BY e.date_echeance, a.demandee_le, e.rang FOR UPDATE OF e")
                .param("chauffeur", chauffeurId).query(LectureSql::echeance).list();
    }

    @Override
    public void imputer(UUID remboursementId, UUID echeanceId, long montant) {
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

    @Override
    public Optional<Echeance> prochaineOuverte(UUID chauffeurId) {
        return jdbc.sql("SELECT e.* FROM echeance e JOIN avance a ON a.id = e.avance_id"
                        + " WHERE a.chauffeur_id = :id AND " + OUVERTE + " AND " + DETTE_OUVERTE
                        + " ORDER BY e.date_echeance LIMIT 1")
                .param("id", chauffeurId).query(LectureSql::echeance).optional();
    }

    @Override
    public Optional<Instant> plusAncienneOuverte(UUID chauffeurId) {
        return jdbc.sql("SELECT min(e.date_echeance) FROM echeance e JOIN avance a ON a.id = e.avance_id"
                        + " WHERE a.chauffeur_id = :id AND " + OUVERTE + " AND " + DETTE_OUVERTE)
                .param("id", chauffeurId).query(Timestamp.class).optional().map(Timestamp::toInstant);
    }

    @Override
    public long duAu(UUID chauffeurId, Instant limite) {
        return jdbc.sql("SELECT COALESCE(SUM(e.montant - e.montant_rembourse), 0)"
                        + " FROM echeance e JOIN avance a ON a.id = e.avance_id"
                        + " WHERE a.chauffeur_id = :c AND " + DETTE_OUVERTE + " AND " + OUVERTE
                        + " AND e.date_echeance <= :limite")
                .param("c", chauffeurId).param("limite", Timestamp.from(limite)).query(Long.class).single();
    }

    @Override
    public List<CandidatRetenue> candidatsRetenue(Instant limite) {
        return jdbc.sql("SELECT c.id, c.yango_driver_id, SUM(e.montant - e.montant_rembourse) AS du"
                        + " FROM chauffeur c JOIN avance a ON a.chauffeur_id = c.id JOIN echeance e ON e.avance_id = a.id"
                        + " WHERE c.retenue_autorisee AND c.yango_driver_id IS NOT NULL AND " + DETTE_OUVERTE
                        + " AND " + OUVERTE + " AND e.date_echeance <= :limite"
                        + " AND NOT EXISTS (SELECT 1 FROM retenue r WHERE r.chauffeur_id = c.id AND r.statut = 'EN_COURS')"
                        + " GROUP BY c.id, c.yango_driver_id")
                .param("limite", Timestamp.from(limite))
                .query((rs, i) -> new CandidatRetenue(rs.getObject("id", UUID.class), rs.getString("yango_driver_id"),
                        rs.getLong("du")))
                .list();
    }

    @Override
    public List<UUID> marquerRetards(Instant maintenant) {
        return jdbc.sql("""
                        UPDATE echeance SET statut = 'EN_RETARD'
                         WHERE statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE') AND date_echeance < :maintenant
                        RETURNING avance_id
                        """)
                .param("maintenant", Timestamp.from(maintenant)).query(UUID.class).list();
    }

    @Override
    public List<EcheanceSuivie> ouvertesJusqua(Instant horizon) {
        return jdbc.sql("SELECT e.id, e.avance_id, e.montant - e.montant_rembourse AS restant, e.date_echeance,"
                        + " a.chauffeur_id, a.statut AS statut_avance, c.nom, c.prenom, c.telephone, c.retenue_autorisee"
                        + " FROM echeance e JOIN avance a ON a.id = e.avance_id JOIN chauffeur c ON c.id = a.chauffeur_id"
                        + " WHERE " + OUVERTE + " AND " + DETTE_OUVERTE + " AND e.date_echeance <= :horizon")
                .param("horizon", Timestamp.from(horizon))
                .query((rs, i) -> new EcheanceSuivie(rs.getObject("id", UUID.class), rs.getObject("avance_id", UUID.class),
                        rs.getObject("chauffeur_id", UUID.class),
                        ((rs.getString("prenom") == null ? "" : rs.getString("prenom") + " ")
                                + (rs.getString("nom") == null ? "" : rs.getString("nom"))).trim(),
                        rs.getString("telephone"), rs.getBoolean("retenue_autorisee"), rs.getLong("restant"),
                        rs.getTimestamp("date_echeance").toInstant(), StatutAvance.valueOf(rs.getString("statut_avance"))))
                .list();
    }

    @Override
    public boolean enregistrerRelance(UUID echeanceId, PalierRelance palier) {
        return jdbc.sql("INSERT INTO relance (echeance_id, type) VALUES (:e, :t) ON CONFLICT DO NOTHING")
                .param("e", echeanceId).param("t", palier.name()).update() == 1;
    }
}
