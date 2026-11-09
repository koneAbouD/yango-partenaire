package ci.tmk.partenaire.activite.internal;

import java.sql.Date;
import java.time.LocalDate;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Recalcule une journée d'{@code activite_journaliere} depuis les données brutes (idempotent).
 * <ul>
 *   <li>courses terminées : commandes {@code complete}, date = {@code ended_at} à Abidjan ;</li>
 *   <li>marge partenaire : opposé de la somme des transactions des catégories {@code COMMISSION_PARC}
 *       (la commission est un débit sur le compte du chauffeur, ADR 0006).</li>
 * </ul>
 * {@code heures_connexion} n'est pas touché (alimenté par {@code supply-hours} au lot 4).
 */
@Component
class AgregationActivite {

    private final JdbcClient jdbc;

    AgregationActivite(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void recalculer(String yangoDriverId, LocalDate date) {
        jdbc.sql("""
                        INSERT INTO activite_journaliere (chauffeur_id, date, nb_courses_terminees, nb_annulees,
                            revenu_brut, marge_partenaire, maj_le)
                        SELECT c.id, :date,
                               (SELECT count(*) FROM course_yango k
                                 WHERE k.yango_driver_id = c.yango_driver_id AND k.statut = 'complete'
                                   AND (k.ended_at AT TIME ZONE 'Africa/Abidjan')::date = :date),
                               (SELECT count(*) FROM course_yango k
                                 WHERE k.yango_driver_id = c.yango_driver_id AND k.statut = 'cancelled'
                                   AND (COALESCE(k.ended_at, k.booked_at) AT TIME ZONE 'Africa/Abidjan')::date = :date),
                               (SELECT COALESCE(SUM(k.prix), 0) FROM course_yango k
                                 WHERE k.yango_driver_id = c.yango_driver_id AND k.statut = 'complete'
                                   AND (k.ended_at AT TIME ZONE 'Africa/Abidjan')::date = :date),
                               (SELECT COALESCE(-SUM(t.montant), 0) FROM transaction_yango t
                                  JOIN categorie_transaction_yango g ON g.id = t.categorie_id AND g.usage = 'COMMISSION_PARC'
                                 WHERE t.yango_driver_id = c.yango_driver_id
                                   AND (t.event_at AT TIME ZONE 'Africa/Abidjan')::date = :date),
                               now()
                          FROM chauffeur c WHERE c.yango_driver_id = :driver
                        ON CONFLICT (chauffeur_id, date) DO UPDATE
                           SET nb_courses_terminees = EXCLUDED.nb_courses_terminees, nb_annulees = EXCLUDED.nb_annulees,
                               revenu_brut = EXCLUDED.revenu_brut, marge_partenaire = EXCLUDED.marge_partenaire,
                               maj_le = now()
                        """)
                .param("driver", yangoDriverId)
                .param("date", Date.valueOf(date))
                .update();
    }
}
