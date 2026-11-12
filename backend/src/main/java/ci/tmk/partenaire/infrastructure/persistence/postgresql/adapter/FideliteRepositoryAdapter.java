package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.fidelite.CoursesDuJour;
import ci.tmk.partenaire.application.domain.fidelite.EcheancePonctuelle;
import ci.tmk.partenaire.application.domain.fidelite.MetriquesChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.OffreBienvenue;
import ci.tmk.partenaire.application.domain.fidelite.ParrainageEligible;
import ci.tmk.partenaire.application.domain.fidelite.SituationNiveau;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class FideliteRepositoryAdapter implements FideliteRepository {

    /** Chauffeurs pris en compte par la fidélité : actifs dans le parc et non licenciés chez Yango. */
    private static final String ACTIF = "c.statut = 'ACTIF' AND COALESCE(c.work_status_yango, 'working') <> 'fired'";

    private final JdbcClient jdbc;

    FideliteRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<MetriquesChauffeur> metriques(LocalDate debut, LocalDate fin, LocalDate reference, UUID chauffeurId) {
        return jdbc.sql("""
                        SELECT c.id, c.yango_driver_id, c.niveau,
                               COALESCE(a.courses, 0) AS courses, COALESCE(a.heures, 0) AS heures,
                               COALESCE(a.annulees, 0) AS annulees, COALESCE(r.montant, 0) AS rembourse,
                               COALESCE(e.retards, 0) AS retards,
                               :reference - (COALESCE(c.date_inscription, c.cree_yango_le, c.cree_le)
                                             AT TIME ZONE 'Africa/Abidjan')::date AS anciennete,
                               COALESCE(f.filleuls, 0) AS filleuls
                          FROM chauffeur c
                          LEFT JOIN LATERAL (SELECT SUM(nb_courses_terminees) AS courses, SUM(heures_connexion) AS heures,
                                                    SUM(nb_annulees) AS annulees
                                               FROM activite_journaliere
                                              WHERE chauffeur_id = c.id AND date BETWEEN :debut AND :fin) a ON true
                          LEFT JOIN LATERAL (SELECT SUM(montant) AS montant FROM remboursement
                                              WHERE chauffeur_id = c.id AND date >= :debutTs AND date < :finTs) r ON true
                          LEFT JOIN LATERAL (SELECT COUNT(*) AS retards FROM echeance ec
                                               JOIN avance av ON av.id = ec.avance_id
                                              WHERE av.chauffeur_id = c.id
                                                AND ec.date_echeance >= :debutTs AND ec.date_echeance < :finTs
                                                AND (ec.statut = 'EN_RETARD'
                                                     OR (ec.soldee_le IS NOT NULL AND ec.soldee_le > ec.date_echeance))) e
                                 ON true
                          LEFT JOIN LATERAL (SELECT COUNT(*) AS filleuls FROM chauffeur fc
                                              WHERE fc.parrain_id = c.id
                                                AND EXISTS (SELECT 1 FROM activite_journaliere aj
                                                             WHERE aj.chauffeur_id = fc.id AND aj.nb_courses_terminees > 0
                                                               AND aj.date BETWEEN :debut AND :fin)) f ON true
                         WHERE %s AND (CAST(:id AS uuid) IS NULL OR c.id = :id)
                         ORDER BY c.id
                        """.formatted(ACTIF))
                .param("debut", Date.valueOf(debut)).param("fin", Date.valueOf(fin))
                .param("debutTs", debutJour(debut)).param("finTs", debutJour(fin.plusDays(1)))
                .param("reference", Date.valueOf(reference)).param("id", chauffeurId)
                .query((rs, i) -> {
                    int courses = rs.getInt("courses");
                    int annulees = rs.getInt("annulees");
                    BigDecimal taux = courses + annulees == 0 ? BigDecimal.ZERO
                            : BigDecimal.valueOf(annulees * 100L).divide(BigDecimal.valueOf(courses + annulees), 2,
                            RoundingMode.HALF_UP);
                    return new MetriquesChauffeur(rs.getObject("id", UUID.class), rs.getString("yango_driver_id"),
                            rs.getString("niveau"), courses, rs.getBigDecimal("heures"), rs.getLong("rembourse"),
                            rs.getInt("retards"), Math.max(rs.getInt("anciennete"), 0), rs.getInt("filleuls"), taux);
                }).list();
    }

    @Override
    public List<CoursesDuJour> coursesDuJour(LocalDate jour) {
        return jdbc.sql("""
                        SELECT c.id, a.nb_courses_terminees, n.multiplicateur_points
                          FROM activite_journaliere a JOIN chauffeur c ON c.id = a.chauffeur_id
                          JOIN niveau_fidelite n ON n.code = c.niveau
                         WHERE a.date = :jour AND a.nb_courses_terminees > 0 AND %s
                        """.formatted(ACTIF))
                .param("jour", Date.valueOf(jour))
                .query((rs, i) -> new CoursesDuJour(rs.getObject("id", UUID.class), rs.getInt("nb_courses_terminees"),
                        rs.getBigDecimal("multiplicateur_points"))).list();
    }

    @Override
    public List<EcheancePonctuelle> echeancesSoldeesALHeure(LocalDate jour) {
        return jdbc.sql("""
                        SELECT ec.id, av.chauffeur_id FROM echeance ec JOIN avance av ON av.id = ec.avance_id
                         WHERE ec.statut = 'SOLDEE' AND ec.soldee_le <= ec.date_echeance
                           AND ec.soldee_le >= :debut AND ec.soldee_le < :fin
                        """)
                .param("debut", debutJour(jour)).param("fin", debutJour(jour.plusDays(1)))
                .query((rs, i) -> new EcheancePonctuelle(rs.getObject("id", UUID.class),
                        rs.getObject("chauffeur_id", UUID.class))).list();
    }

    @Override
    public Map<UUID, Long> montantsRembourses(LocalDate debut, LocalDate fin) {
        Map<UUID, Long> montants = new HashMap<>();
        jdbc.sql("""
                        SELECT r.chauffeur_id, SUM(r.montant) AS total FROM remboursement r
                          JOIN chauffeur c ON c.id = r.chauffeur_id
                         WHERE r.date >= :debut AND r.date < :fin AND %s
                         GROUP BY r.chauffeur_id
                        """.formatted(ACTIF))
                .param("debut", debutJour(debut)).param("fin", debutJour(fin.plusDays(1)))
                .query(rs -> {
                    montants.put(rs.getObject("chauffeur_id", UUID.class), rs.getLong("total"));
                });
        return montants;
    }

    @Override
    public List<SituationNiveau> situationsNiveau(LocalDate debut, LocalDate fin) {
        return jdbc.sql("""
                        SELECT c.id, c.yango_driver_id, c.niveau, c.work_rule_id,
                               COALESCE((SELECT SUM(nb_courses_terminees) FROM activite_journaliere
                                          WHERE chauffeur_id = c.id AND date BETWEEN :debut AND :fin), 0) AS courses,
                               EXISTS (SELECT 1 FROM echeance ec JOIN avance av ON av.id = ec.avance_id
                                        WHERE av.chauffeur_id = c.id
                                          AND ec.date_echeance >= :debutTs AND ec.date_echeance < :finTs
                                          AND (ec.statut = 'EN_RETARD'
                                               OR (ec.soldee_le IS NOT NULL AND ec.soldee_le > ec.date_echeance)))
                                   AS retard,
                               EXISTS (SELECT 1 FROM offre_bienvenue o WHERE o.chauffeur_id = c.id
                                          AND o.statut <> 'TERMINEE') AS bienvenue
                          FROM chauffeur c WHERE %s ORDER BY c.id
                        """.formatted(ACTIF))
                .param("debut", Date.valueOf(debut)).param("fin", Date.valueOf(fin))
                .param("debutTs", debutJour(debut)).param("finTs", debutJour(fin.plusDays(1)))
                .query((rs, i) -> new SituationNiveau(rs.getObject("id", UUID.class), rs.getString("yango_driver_id"),
                        rs.getString("niveau"), rs.getString("work_rule_id"), rs.getInt("courses"),
                        rs.getBoolean("retard"), rs.getBoolean("bienvenue"))).list();
    }

    @Override
    public boolean enregistrerHistorique(UUID chauffeurId, String mois, String ancien, String nouveau, int courses,
                                         boolean retard) {
        return jdbc.sql("""
                        INSERT INTO historique_niveau (chauffeur_id, mois, ancien_niveau, niveau, courses, retard)
                        VALUES (:c, :mois, :ancien, :nouveau, :courses, :retard) ON CONFLICT DO NOTHING
                        """)
                .param("c", chauffeurId).param("mois", mois).param("ancien", ancien).param("nouveau", nouveau)
                .param("courses", courses).param("retard", retard).update() == 1;
    }

    @Override
    public void changerNiveau(UUID chauffeurId, String niveau) {
        jdbc.sql("UPDATE chauffeur SET niveau = :n WHERE id = :c").param("c", chauffeurId).param("n", niveau).update();
    }

    @Override
    public void changerRegleTravail(UUID chauffeurId, String workRuleId) {
        jdbc.sql("UPDATE chauffeur SET work_rule_id = :w WHERE id = :c").param("c", chauffeurId).param("w", workRuleId)
                .update();
    }

    @Override
    public Optional<UUID> chauffeurParCodeParrainage(String code) {
        List<UUID> ids = jdbc.sql("SELECT id FROM chauffeur WHERE upper(left(CAST(id AS text), 8)) = upper(:code)")
                .param("code", code).query(UUID.class).list();
        return ids.size() == 1 ? Optional.of(ids.getFirst()) : Optional.empty();
    }

    @Override
    public void definirParrain(UUID filleulId, UUID parrainId) {
        jdbc.sql("UPDATE chauffeur SET parrain_id = :p WHERE id = :f").param("f", filleulId).param("p", parrainId)
                .update();
    }

    @Override
    public int nombreFilleuls(UUID parrainId) {
        return jdbc.sql("SELECT COUNT(*) FROM chauffeur WHERE parrain_id = :p").param("p", parrainId)
                .query(Integer.class).single();
    }

    @Override
    public List<ParrainageEligible> parrainagesEligibles(int coursesRequises, int jours) {
        return jdbc.sql("""
                        SELECT p.id AS parrain, p.yango_driver_id AS parrain_yango, f.id AS filleul,
                               f.yango_driver_id AS filleul_yango, concat_ws(' ', f.prenom, f.nom) AS nom,
                               d.debut, d.courses
                          FROM chauffeur f JOIN chauffeur p ON p.id = f.parrain_id
                          CROSS JOIN LATERAL (
                              SELECT (COALESCE(f.date_inscription, f.cree_yango_le, f.cree_le)
                                      AT TIME ZONE 'Africa/Abidjan')::date AS debut) i
                          CROSS JOIN LATERAL (
                              SELECT i.debut, COALESCE(SUM(a.nb_courses_terminees), 0) AS courses
                                FROM activite_journaliere a
                               WHERE a.chauffeur_id = f.id AND a.date >= i.debut AND a.date < i.debut + :jours) d
                         WHERE p.statut = 'ACTIF' AND p.yango_driver_id IS NOT NULL AND f.yango_driver_id IS NOT NULL
                           AND d.courses >= :requis
                           AND NOT EXISTS (SELECT 1 FROM recompense r WHERE r.type = 'PARRAINAGE' AND r.filleul_id = f.id)
                        """)
                .param("jours", jours).param("requis", coursesRequises)
                .query((rs, i) -> new ParrainageEligible(rs.getObject("parrain", UUID.class),
                        rs.getString("parrain_yango"), rs.getObject("filleul", UUID.class),
                        rs.getString("filleul_yango"), rs.getString("nom"), rs.getDate("debut").toLocalDate(),
                        rs.getInt("courses"))).list();
    }

    @Override
    public void ouvrirOffreBienvenue(UUID chauffeurId, String workRuleId, Instant debut, Instant fin) {
        jdbc.sql("""
                        INSERT INTO offre_bienvenue (chauffeur_id, work_rule_id, debut, fin, statut)
                        VALUES (:c, :w, :debut, :fin, 'ACTIVE') ON CONFLICT (chauffeur_id) DO NOTHING
                        """)
                .param("c", chauffeurId).param("w", workRuleId).param("debut", LectureSql.horodatage(debut))
                .param("fin", LectureSql.horodatage(fin)).update();
    }

    @Override
    public List<OffreBienvenue> offresEchues(Instant maintenant) {
        return jdbc.sql(SELECT_OFFRE + " WHERE o.statut = 'ACTIVE' AND o.fin <= :maintenant ORDER BY o.fin")
                .param("maintenant", LectureSql.horodatage(maintenant)).query(FideliteRepositoryAdapter::offre).list();
    }

    @Override
    public void marquerRetourOffre(UUID chauffeurId, UUID operationYangoId) {
        jdbc.sql("UPDATE offre_bienvenue SET statut = 'RETOUR_EN_COURS', operation_yango_id = :op WHERE chauffeur_id = :c")
                .param("c", chauffeurId).param("op", operationYangoId).update();
    }

    @Override
    public Optional<OffreBienvenue> offreParOperation(UUID operationYangoId) {
        return jdbc.sql(SELECT_OFFRE + " WHERE o.operation_yango_id = :op").param("op", operationYangoId)
                .query(FideliteRepositoryAdapter::offre).optional();
    }

    @Override
    public void terminerOffre(UUID chauffeurId) {
        jdbc.sql("UPDATE offre_bienvenue SET statut = 'TERMINEE' WHERE chauffeur_id = :c").param("c", chauffeurId)
                .update();
    }

    private static final String SELECT_OFFRE = """
            SELECT o.*, c.yango_driver_id, c.niveau FROM offre_bienvenue o JOIN chauffeur c ON c.id = o.chauffeur_id
            """;

    private static OffreBienvenue offre(java.sql.ResultSet rs, int ligne) throws java.sql.SQLException {
        return new OffreBienvenue(rs.getObject("chauffeur_id", UUID.class), rs.getString("yango_driver_id"),
                rs.getString("niveau"), rs.getString("work_rule_id"), LectureSql.instant(rs, "debut"),
                LectureSql.instant(rs, "fin"), rs.getString("statut"), rs.getObject("operation_yango_id", UUID.class));
    }

    private static java.sql.Timestamp debutJour(LocalDate jour) {
        return LectureSql.horodatage(jour.atStartOfDay(Horaires.FUSEAU_METIER).toInstant());
    }
}
