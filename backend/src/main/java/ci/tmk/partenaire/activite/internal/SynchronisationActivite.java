package ci.tmk.partenaire.activite.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import ci.tmk.partenaire.commun.HorlogeConfig;
import ci.tmk.partenaire.yango.CommandeYango;
import ci.tmk.partenaire.yango.FluxSync;
import ci.tmk.partenaire.yango.Page;
import ci.tmk.partenaire.yango.RequetePeriode;
import ci.tmk.partenaire.yango.SyncEtatService;
import ci.tmk.partenaire.yango.TransactionParcYango;
import ci.tmk.partenaire.yango.YangoApiException;
import ci.tmk.partenaire.yango.YangoFleetClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Synchronisation rejouable des commandes et des transactions du parc, puis recalcul des journées touchées.
 */
@Service
public class SynchronisationActivite {

    private static final Logger LOG = LoggerFactory.getLogger(SynchronisationActivite.class);
    private static final int PAGE_COMMANDES = 50;
    private static final int PAGE_TRANSACTIONS = 1000;

    /** Journée d'un chauffeur Yango à recalculer. */
    record JourneeTouchee(String yangoDriverId, LocalDate date) {
    }

    public record Bilan(int commandes, int transactions, int journees) {
    }

    private final YangoFleetClient yango;
    private final SyncEtatService syncEtat;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final AgregationActivite agregation;
    private final ActiviteProperties conf;
    private final Clock horloge;

    SynchronisationActivite(YangoFleetClient yango, SyncEtatService syncEtat, JdbcClient jdbc,
                            TransactionTemplate transaction, AgregationActivite agregation, ActiviteProperties conf,
                            Clock horloge) {
        this.yango = yango;
        this.syncEtat = syncEtat;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.agregation = agregation;
        this.conf = conf;
        this.horloge = horloge;
    }

    /** Toutes les 15 min : fenêtre glissante [maintenant − 3 h, maintenant[. */
    public Bilan incrementale() {
        Instant fin = horloge.instant();
        return synchroniser(fin.minus(conf.fenetreGlissante()), fin);
    }

    /** Chaque nuit : la journée de la veille (heure d'Abidjan) en entier. */
    public Bilan rattrapageVeille() {
        LocalDate hier = LocalDate.ofInstant(horloge.instant(), HorlogeConfig.FUSEAU_METIER).minusDays(1);
        Instant debut = hier.atStartOfDay(HorlogeConfig.FUSEAU_METIER).toInstant();
        return synchroniser(debut, hier.plusDays(1).atStartOfDay(HorlogeConfig.FUSEAU_METIER).toInstant());
    }

    public Bilan synchroniser(Instant debut, Instant fin) {
        Set<JourneeTouchee> touchees = new HashSet<>();
        int commandes = synchroniserCommandes(debut, fin, touchees);
        int transactions = synchroniserTransactions(debut, fin, touchees);
        transaction.executeWithoutResult(s -> touchees.forEach(j -> agregation.recalculer(j.yangoDriverId(), j.date())));
        Bilan bilan = new Bilan(commandes, transactions, touchees.size());
        LOG.info("Synchronisation de l'activité [{} ; {}[ : {}", debut, fin, bilan);
        return bilan;
    }

    private int synchroniserCommandes(Instant debut, Instant fin, Set<JourneeTouchee> touchees) {
        int total = 0;
        String curseur = null;
        try {
            do {
                Page<CommandeYango> page = yango.listerCommandes(new RequetePeriode(debut, fin, curseur, PAGE_COMMANDES));
                transaction.executeWithoutResult(s -> page.elements().forEach(this::enregistrer));
                for (CommandeYango c : page.elements()) {
                    Instant reference = c.endedAt() != null ? c.endedAt() : c.bookedAt();
                    if (c.yangoDriverId() != null && reference != null) {
                        touchees.add(new JourneeTouchee(c.yangoDriverId(), jour(reference)));
                    }
                }
                total += page.elements().size();
                curseur = page.curseurSuivant();
            } while (curseur != null);
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.COMMANDES, e.getMessage());
            throw e;
        }
        syncEtat.enregistrerSucces(FluxSync.COMMANDES, debut, fin, null);
        return total;
    }

    private int synchroniserTransactions(Instant debut, Instant fin, Set<JourneeTouchee> touchees) {
        int total = 0;
        String curseur = null;
        try {
            do {
                Page<TransactionParcYango> page = yango.listerTransactionsParc(
                        new RequetePeriode(debut, fin, curseur, PAGE_TRANSACTIONS));
                transaction.executeWithoutResult(s -> page.elements().forEach(this::enregistrer));
                for (TransactionParcYango t : page.elements()) {
                    if (t.yangoDriverId() != null && t.eventAt() != null) {
                        touchees.add(new JourneeTouchee(t.yangoDriverId(), jour(t.eventAt())));
                    }
                }
                total += page.elements().size();
                curseur = page.curseurSuivant();
            } while (curseur != null);
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.TRANSACTIONS, e.getMessage());
            throw e;
        }
        syncEtat.enregistrerSucces(FluxSync.TRANSACTIONS, debut, fin, null);
        return total;
    }

    private void enregistrer(CommandeYango c) {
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
                .param("booked", ts(c.bookedAt())).param("ended", ts(c.endedAt())).param("prix", c.prix())
                .param("paiement", c.modePaiement()).param("categorie", c.categorie())
                .update();
    }

    private void enregistrer(TransactionParcYango t) {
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
                .param("montant", t.montant()).param("event", ts(t.eventAt())).param("order", t.orderId())
                .param("description", t.description())
                .update();
    }

    private static LocalDate jour(Instant instant) {
        return LocalDate.ofInstant(instant, HorlogeConfig.FUSEAU_METIER);
    }

    private static Timestamp ts(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}
