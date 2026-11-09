package ci.tmk.partenaire.credit.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.credit.DetteEnRetard;
import ci.tmk.partenaire.credit.IndicateursCredit;
import ci.tmk.partenaire.credit.StatutAvance;
import ci.tmk.partenaire.credit.TableauDeBordCredit;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class IndicateursCreditImpl implements IndicateursCredit {

    private final JdbcClient jdbc;
    private final Clock horloge;

    IndicateursCreditImpl(JdbcClient jdbc, Clock horloge) {
        this.jdbc = jdbc;
        this.horloge = horloge;
    }

    @Override
    @Transactional(readOnly = true)
    public TableauDeBordCredit tableauDeBord() {
        Instant maintenant = horloge.instant();
        Timestamp now = Timestamp.from(maintenant);
        Timestamp il7j = Timestamp.from(maintenant.minus(Duration.ofDays(7)));
        Timestamp il30j = Timestamp.from(maintenant.minus(Duration.ofDays(30)));

        long encoursTotal = jdbc.sql("SELECT COALESCE(SUM(encours), 0) FROM solde_chauffeur WHERE encours > 0")
                .query(Long.class).single();
        Map<String, Object> tranches = jdbc.sql("""
                        SELECT
                          COALESCE(SUM(r) FILTER (WHERE j BETWEEN 1 AND 3), 0)   AS t1,
                          COALESCE(SUM(r) FILTER (WHERE j BETWEEN 4 AND 15), 0)  AS t2,
                          COALESCE(SUM(r) FILTER (WHERE j BETWEEN 16 AND 30), 0) AS t3,
                          COALESCE(SUM(r) FILTER (WHERE j > 30), 0)              AS t4
                        FROM (
                          SELECT e.montant - e.montant_rembourse AS r,
                                 GREATEST(1, CEIL(EXTRACT(EPOCH FROM (:now - e.date_echeance)) / 86400))::int AS j
                            FROM echeance e JOIN avance a ON a.id = e.avance_id
                           WHERE e.statut = 'EN_RETARD'
                             AND a.statut IN ('EN_RETARD', 'CONTENTIEUX', 'PARTIELLEMENT_REMBOURSEE', 'EN_COURS')
                        ) retards
                        """)
                .param("now", now).query().singleRow();

        Double part = jdbc.sql("""
                        SELECT 100.0 * SUM(montant) FILTER (WHERE canal = 'RETENUE_YANGO') / NULLIF(SUM(montant), 0)
                          FROM remboursement WHERE date >= :depuis
                        """)
                .param("depuis", il30j).query(Double.class).optional().orElse(null);
        Double delai = jdbc.sql("""
                        SELECT AVG(EXTRACT(EPOCH FROM (e.soldee_le - a.debut_le)) / 3600.0)
                          FROM echeance e JOIN avance a ON a.id = e.avance_id
                         WHERE e.statut = 'SOLDEE' AND e.soldee_le >= :depuis
                        """)
                .param("depuis", il30j).query(Double.class).optional().orElse(null);

        List<TableauDeBordCredit.Debiteur> top = jdbc.sql("""
                        SELECT s.chauffeur_id, TRIM(COALESCE(c.prenom, '') || ' ' || COALESCE(c.nom, '')) AS nom, s.encours
                          FROM solde_chauffeur s JOIN chauffeur c ON c.id = s.chauffeur_id
                         WHERE s.encours > 0 ORDER BY s.encours DESC LIMIT 10
                        """)
                .query((rs, i) -> new TableauDeBordCredit.Debiteur(rs.getObject("chauffeur_id", UUID.class),
                        rs.getString("nom"), rs.getLong("encours")))
                .list();
        List<TableauDeBordCredit.EncoursGestionnaire> parGestionnaire = jdbc.sql("""
                        SELECT a.valide_par, SUM(e.montant - e.montant_rembourse) AS encours
                          FROM avance a JOIN echeance e ON e.avance_id = a.id
                         WHERE a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')
                           AND e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                         GROUP BY a.valide_par ORDER BY encours DESC
                        """)
                .query((rs, i) -> new TableauDeBordCredit.EncoursGestionnaire(rs.getString("valide_par"),
                        rs.getLong("encours")))
                .list();
        long echecs = jdbc.sql("SELECT count(*) FROM avance WHERE statut = 'ECHEC_RECHARGE' AND maj_le >= :depuis")
                .param("depuis", il30j).query(Long.class).single();
        long aValider = jdbc.sql("SELECT count(*) FROM avance WHERE statut = 'DEMANDEE'").query(Long.class).single();

        return new TableauDeBordCredit(encoursTotal, ((Number) tranches.get("t1")).longValue(),
                ((Number) tranches.get("t2")).longValue(), ((Number) tranches.get("t3")).longValue(),
                ((Number) tranches.get("t4")).longValue(), tauxRecouvrement(il7j, now), tauxRecouvrement(il30j, now),
                part, delai, top, parGestionnaire, echecs, aValider);
    }

    /** Part remboursée des échéances arrivées à terme sur la période (hors annulées). */
    private Double tauxRecouvrement(Timestamp depuis, Timestamp jusqua) {
        return jdbc.sql("""
                        SELECT 100.0 * SUM(montant_rembourse) / NULLIF(SUM(montant), 0)
                          FROM echeance WHERE statut <> 'ANNULEE' AND date_echeance BETWEEN :depuis AND :jusqua
                        """)
                .param("depuis", depuis).param("jusqua", jusqua).query(Double.class).optional().orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DetteEnRetard> dettesEnRetard(int limite) {
        Instant maintenant = horloge.instant();
        return jdbc.sql("""
                        SELECT a.id, a.chauffeur_id, a.statut, a.contentieux_propose_le,
                               TRIM(COALESCE(c.prenom, '') || ' ' || COALESCE(c.nom, '')) AS nom, c.telephone,
                               SUM(e.montant - e.montant_rembourse) AS restant, MIN(e.date_echeance) AS plus_ancienne
                          FROM avance a
                          JOIN chauffeur c ON c.id = a.chauffeur_id
                          JOIN echeance e ON e.avance_id = a.id
                         WHERE a.statut IN ('EN_RETARD', 'CONTENTIEUX')
                           AND e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                         GROUP BY a.id, c.prenom, c.nom, c.telephone
                         ORDER BY plus_ancienne LIMIT :limite
                        """)
                .param("limite", limite)
                .query((rs, i) -> {
                    Instant plusAncienne = rs.getTimestamp("plus_ancienne").toInstant();
                    return new DetteEnRetard(rs.getObject("id", UUID.class), rs.getObject("chauffeur_id", UUID.class),
                            rs.getString("nom"), rs.getString("telephone"), StatutAvance.valueOf(rs.getString("statut")),
                            rs.getLong("restant"), plusAncienne,
                            Math.max(0, Duration.between(plusAncienne, maintenant).toDays()),
                            rs.getTimestamp("contentieux_propose_le") != null);
                })
                .list();
    }
}
