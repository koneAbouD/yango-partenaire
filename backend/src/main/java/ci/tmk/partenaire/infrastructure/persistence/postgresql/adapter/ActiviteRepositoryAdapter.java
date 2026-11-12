package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.activite.ActiviteJour;
import ci.tmk.partenaire.application.domain.yango.CommandeYango;
import ci.tmk.partenaire.application.domain.yango.TransactionParcYango;
import ci.tmk.partenaire.application.ports.persistence.ActiviteRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Données d'activité. Le recalcul d'une journée se fait en SQL (ADR 0006) :
 * <ul>
 *   <li>courses terminées : commandes {@code complete}, date = {@code ended_at} à Abidjan ;</li>
 *   <li>marge partenaire : opposé de la somme des transactions des catégories {@code COMMISSION_PARC}.</li>
 * </ul>
 * {@code heures_connexion} n'est pas touché (alimenté par {@code supply-hours} au lot 4).
 */
@Repository
class ActiviteRepositoryAdapter implements ActiviteRepository {

    private final JdbcClient jdbc;

    ActiviteRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void enregistrerCommande(CommandeYango c) {
        jdbc.sql("""
                        INSERT INTO course_yango (order_id, yango_driver_id, statut, booked_at, ended_at, prix,
                            mode_paiement, categorie)
                        VALUES (:id, :driver, :statut, :booked, :ended, :prix, :paiement, :categorie)
                        ON CONFLICT (order_id) DO UPDATE
                           SET yango_driver_id = EXCLUDED.yango_driver_id, statut = EXCLUDED.statut,
                               booked_at = EXCLUDED.booked_at, ended_at = EXCLUDED.ended_at, prix = EXCLUDED.prix,
                               mode_paiement = EXCLUDED.mode_paiement, categorie = EXCLUDED.categorie, maj_le = now()
                        """)
                .param("id", c.orderId()).param("driver", c.yangoDriverId()).param("statut", c.statut())
                .param("booked", LectureSql.horodatage(c.bookedAt())).param("ended", LectureSql.horodatage(c.endedAt()))
                .param("prix", c.prix()).param("paiement", c.modePaiement()).param("categorie", c.categorie())
                .update();
    }

    @Override
    public void enregistrerTransaction(TransactionParcYango t) {
        jdbc.sql("""
                        INSERT INTO transaction_yango (id, yango_driver_id, categorie_id, montant, event_at, order_id,
                            description)
                        VALUES (:id, :driver, :categorie, :montant, :event, :order, :description)
                        ON CONFLICT (id) DO UPDATE
                           SET yango_driver_id = EXCLUDED.yango_driver_id, categorie_id = EXCLUDED.categorie_id,
                               montant = EXCLUDED.montant, event_at = EXCLUDED.event_at, order_id = EXCLUDED.order_id,
                               description = EXCLUDED.description, maj_le = now()
                        """)
                .param("id", t.id()).param("driver", t.yangoDriverId()).param("categorie", t.categorieId())
                .param("montant", t.montant()).param("event", LectureSql.horodatage(t.eventAt()))
                .param("order", t.orderId()).param("description", t.description())
                .update();
    }

    @Override
    public void recalculerJournee(String yangoDriverId, LocalDate date) {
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
                .param("driver", yangoDriverId).param("date", Date.valueOf(date))
                .update();
    }

    @Override
    public List<ActiviteJour> activite(UUID chauffeurId, LocalDate du, LocalDate au) {
        return jdbc.sql("""
                        SELECT * FROM activite_journaliere
                         WHERE chauffeur_id = :c AND date BETWEEN :du AND :au ORDER BY date
                        """)
                .param("c", chauffeurId).param("du", Date.valueOf(du)).param("au", Date.valueOf(au))
                .query((rs, i) -> new ActiviteJour(chauffeurId, rs.getDate("date").toLocalDate(),
                        rs.getInt("nb_courses_terminees"), rs.getInt("nb_annulees"), rs.getBigDecimal("heures_connexion"),
                        rs.getLong("revenu_brut"), rs.getLong("marge_partenaire")))
                .list();
    }

    @Override
    public ActiviteJour cumul(UUID chauffeurId, LocalDate du, LocalDate au) {
        return jdbc.sql("""
                        SELECT COALESCE(SUM(nb_courses_terminees), 0) AS courses, COALESCE(SUM(nb_annulees), 0) AS annulees,
                               COALESCE(SUM(heures_connexion), 0) AS heures, COALESCE(SUM(revenu_brut), 0) AS revenu,
                               COALESCE(SUM(marge_partenaire), 0) AS marge
                          FROM activite_journaliere WHERE chauffeur_id = :c AND date BETWEEN :du AND :au
                        """)
                .param("c", chauffeurId).param("du", Date.valueOf(du)).param("au", Date.valueOf(au))
                .query((rs, i) -> new ActiviteJour(chauffeurId, du, rs.getInt("courses"), rs.getInt("annulees"),
                        rs.getBigDecimal("heures") == null ? BigDecimal.ZERO : rs.getBigDecimal("heures"),
                        rs.getLong("revenu"), rs.getLong("marge")))
                .single();
    }
}
