package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.ChauffeurApporte;
import ci.tmk.partenaire.application.domain.prospection.CommissionAReprendre;
import ci.tmk.partenaire.application.domain.prospection.LigneCommission;
import ci.tmk.partenaire.application.domain.prospection.Releve;
import ci.tmk.partenaire.application.domain.prospection.TypeCommission;
import ci.tmk.partenaire.application.ports.persistence.ReleveRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ReleveRepositoryAdapter implements ReleveRepository {

    private final JdbcClient jdbc;

    ReleveRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ChauffeurApporte> chauffeursApportes(UUID prospecteurId, YearMonth mois, int joursSuivis) {
        String m = mois.toString();
        return jdbc.sql("""
                        SELECT i.chauffeur_id, i.soumise_le, i.statut = 'FRAUDE' AS fraude,
                               (i.profil_cree_le AT TIME ZONE 'Africa/Abidjan')::date AS cree_le,
                               EXISTS (SELECT 1 FROM commission_prospecteur c WHERE c.chauffeur_id = i.chauffeur_id
                                         AND c.type = 'ACTIVATION' AND c.mois <> :mois) AS activation_primee,
                               EXISTS (SELECT 1 FROM commission_prospecteur c WHERE c.chauffeur_id = i.chauffeur_id
                                         AND c.type = 'RETENTION' AND c.mois <> :mois) AS retention_primee,
                               EXISTS (SELECT 1 FROM commission_prospecteur c WHERE c.chauffeur_id = i.chauffeur_id
                                         AND c.type = 'RECURRENTE' AND c.mois_reference = :mois AND c.mois <> :mois)
                                   AS recurrent_verse,
                               COALESCE((SELECT SUM(a.marge_partenaire) FROM activite_journaliere a
                                          WHERE a.chauffeur_id = i.chauffeur_id AND a.date BETWEEN :debut AND :fin), 0)
                                   AS marge,
                               EXISTS (SELECT 1 FROM echeance e JOIN avance av ON av.id = e.avance_id
                                        WHERE av.chauffeur_id = i.chauffeur_id AND e.statut = 'EN_RETARD') AS en_retard
                          FROM inscription_prospect i
                         WHERE i.prospecteur_id = :p AND i.statut IN ('CREEE', 'FRAUDE')
                           AND i.chauffeur_id IS NOT NULL AND i.profil_cree_le IS NOT NULL
                        """)
                .param("p", prospecteurId).param("mois", m)
                .param("debut", Date.valueOf(mois.atDay(1))).param("fin", Date.valueOf(mois.atEndOfMonth()))
                .query((rs, i) -> {
                    UUID chauffeur = rs.getObject("chauffeur_id", UUID.class);
                    LocalDate creeLe = rs.getDate("cree_le").toLocalDate();
                    return new ChauffeurApporte(chauffeur, rs.getTimestamp("soumise_le").toInstant(), creeLe,
                            coursesParJour(chauffeur, creeLe, joursSuivis), rs.getLong("marge"),
                            rs.getBoolean("activation_primee"), rs.getBoolean("retention_primee"),
                            rs.getBoolean("recurrent_verse"), rs.getBoolean("en_retard"), rs.getBoolean("fraude"));
                })
                .list();
    }

    private Map<LocalDate, Integer> coursesParJour(UUID chauffeurId, LocalDate depuis, int jours) {
        Map<LocalDate, Integer> courses = new HashMap<>();
        jdbc.sql("""
                        SELECT date, nb_courses_terminees FROM activite_journaliere
                         WHERE chauffeur_id = :c AND date BETWEEN :du AND :au
                        """)
                .param("c", chauffeurId).param("du", Date.valueOf(depuis))
                .param("au", Date.valueOf(depuis.plusDays(jours - 1L)))
                .query(rs -> {
                    courses.put(rs.getDate("date").toLocalDate(), rs.getInt("nb_courses_terminees"));
                });
        return courses;
    }

    @Override
    public List<CommissionAReprendre> aReprendre(UUID prospecteurId, String mois) {
        return jdbc.sql("""
                        SELECT c.id, c.chauffeur_id, c.type, c.montant, c.mois
                          FROM commission_prospecteur c
                          JOIN inscription_prospect i ON i.chauffeur_id = c.chauffeur_id AND i.statut = 'FRAUDE'
                         WHERE c.prospecteur_id = :p AND c.montant > 0 AND c.mois <> :mois
                           AND c.type IN ('ACTIVATION', 'RETENTION', 'RECURRENTE')
                           AND NOT EXISTS (SELECT 1 FROM commission_prospecteur r
                                            WHERE r.commission_reprise_id = c.id AND r.mois <> :mois)
                         ORDER BY c.mois
                        """)
                .param("p", prospecteurId).param("mois", mois)
                .query((rs, i) -> new CommissionAReprendre(rs.getObject("id", UUID.class),
                        rs.getObject("chauffeur_id", UUID.class), TypeCommission.valueOf(rs.getString("type")),
                        rs.getLong("montant"), rs.getString("mois")))
                .list();
    }

    @Override
    public Optional<Releve> findByProspecteurEtMois(UUID prospecteurId, String mois) {
        return jdbc.sql("SELECT * FROM releve_prospecteur WHERE prospecteur_id = :p AND mois = :m")
                .param("p", prospecteurId).param("m", mois).query(this::lire).optional();
    }

    @Override
    public Optional<Releve> findByIdPourMiseAJour(UUID id) {
        return jdbc.sql("SELECT * FROM releve_prospecteur WHERE id = :id FOR UPDATE").param("id", id)
                .query(this::lire).optional();
    }

    @Override
    public Releve remplacer(UUID prospecteurId, String mois, List<LigneCommission> lignes, Instant maintenant) {
        long total = lignes.stream().mapToLong(LigneCommission::montant).sum();
        UUID id = jdbc.sql("""
                        INSERT INTO releve_prospecteur (id, prospecteur_id, mois, total, statut, calcule_le)
                        VALUES (:id, :p, :m, :total, 'CALCULE', :le)
                        ON CONFLICT (prospecteur_id, mois) DO UPDATE SET total = EXCLUDED.total, calcule_le = EXCLUDED.calcule_le
                        RETURNING id
                        """)
                .param("id", UUID.randomUUID()).param("p", prospecteurId).param("m", mois).param("total", total)
                .param("le", Timestamp.from(maintenant))
                .query(UUID.class).single();
        jdbc.sql("DELETE FROM commission_prospecteur WHERE releve_id = :r").param("r", id).update();
        for (LigneCommission l : lignes) {
            jdbc.sql("""
                            INSERT INTO commission_prospecteur (id, prospecteur_id, chauffeur_id, releve_id, type, montant,
                                mois, mois_reference, bareme_version, commission_reprise_id, detail)
                            VALUES (:id, :p, :c, :r, :type, :montant, :mois, :ref, :bareme, :reprise, :detail)
                            """)
                    .param("id", UUID.randomUUID()).param("p", prospecteurId).param("c", l.chauffeurId())
                    .param("r", id).param("type", l.type().name()).param("montant", l.montant()).param("mois", mois)
                    .param("ref", l.moisReference()).param("bareme", l.baremeVersion())
                    .param("reprise", l.commissionReprise()).param("detail", l.detail())
                    .update();
        }
        return findByIdPourMiseAJour(id).orElseThrow();
    }

    @Override
    public List<Releve> findByMois(String mois) {
        return jdbc.sql("SELECT * FROM releve_prospecteur WHERE mois = :m ORDER BY total DESC").param("m", mois)
                .query(this::lire).list();
    }

    @Override
    public List<Releve> findByProspecteur(UUID prospecteurId, int limite) {
        return jdbc.sql("SELECT * FROM releve_prospecteur WHERE prospecteur_id = :p ORDER BY mois DESC LIMIT :l")
                .param("p", prospecteurId).param("l", limite).query(this::lire).list();
    }

    @Override
    public void valider(UUID id, String par, Instant le) {
        jdbc.sql("UPDATE releve_prospecteur SET statut = 'VALIDE', valide_par = :par, valide_le = :le WHERE id = :id")
                .param("id", id).param("par", par).param("le", Timestamp.from(le)).update();
    }

    @Override
    public void marquerPaye(UUID id, String canal, String reference, Instant le) {
        jdbc.sql("""
                        UPDATE releve_prospecteur SET statut = 'PAYE', canal_paiement = :canal, reference = :ref, paye_le = :le
                         WHERE id = :id
                        """)
                .param("id", id).param("canal", canal).param("ref", reference).param("le", Timestamp.from(le)).update();
    }

    private Releve lire(ResultSet rs, int ligne) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        List<Releve.Commission> lignes = jdbc.sql("""
                        SELECT * FROM commission_prospecteur WHERE releve_id = :r ORDER BY type, chauffeur_id
                        """)
                .param("r", id)
                .query((l, i) -> new Releve.Commission(l.getObject("id", UUID.class), l.getObject("chauffeur_id", UUID.class),
                        TypeCommission.valueOf(l.getString("type")), l.getLong("montant"), l.getString("mois_reference"),
                        l.getInt("bareme_version"), l.getString("detail")))
                .list();
        return new Releve(id, rs.getObject("prospecteur_id", UUID.class), rs.getString("mois"), rs.getLong("total"),
                rs.getString("statut"), rs.getString("valide_par"), rs.getString("canal_paiement"),
                rs.getString("reference"), LectureSql.instant(rs, "paye_le"), LectureSql.instant(rs, "calcule_le"), lignes);
    }
}
