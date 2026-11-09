package ci.tmk.partenaire.credit.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.commun.HorlogeConfig;
import ci.tmk.partenaire.comptabilite.JournalComptable;
import ci.tmk.partenaire.yango.EcritureSoldeYango;
import ci.tmk.partenaire.yango.OperationYangoService;
import ci.tmk.partenaire.yango.SoldeYango;
import ci.tmk.partenaire.yango.TypeOperationYango;
import ci.tmk.partenaire.yango.YangoApiException;
import ci.tmk.partenaire.yango.YangoFleetClient;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Retenue automatique sur le solde Yango (section 4.2), pour les chauffeurs dont la convention l'autorise et
 * qui ont une échéance due. Montant = min(dû, solde − bloqué − plancher), protégé par {@code balance_min}.
 */
@Component
public class RetenueAutomatique {

    private static final Logger LOG = LoggerFactory.getLogger(RetenueAutomatique.class);

    record Candidat(UUID chauffeurId, String yangoDriverId, long du) {
    }

    private final JdbcClient jdbc;
    private final YangoFleetClient yango;
    private final OperationYangoService operations;
    private final RetenueRepository retenues;
    private final JournalComptable journal;
    private final TransactionTemplate transaction;
    private final CreditProperties.Retenue conf;
    private final Clock horloge;

    RetenueAutomatique(JdbcClient jdbc, YangoFleetClient yango, OperationYangoService operations,
                       RetenueRepository retenues, JournalComptable journal, TransactionTemplate transaction,
                       CreditProperties proprietes, Clock horloge) {
        this.jdbc = jdbc;
        this.yango = yango;
        this.operations = operations;
        this.retenues = retenues;
        this.journal = journal;
        this.transaction = transaction;
        this.conf = proprietes.retenue();
        this.horloge = horloge;
    }

    @Scheduled(cron = "${credit.jobs.retenue-cron:0 5 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "credit-retenue-automatique", lockAtMostFor = "PT50M")
    void planifie() {
        int heure = ZonedDateTime.ofInstant(horloge.instant(), HorlogeConfig.FUSEAU_METIER).getHour();
        if (heure < conf.heureDebut() || heure > conf.heureFin()) {
            return;
        }
        executer();
    }

    /** @return nombre de retenues planifiées */
    public int executer() {
        int planifiees = 0;
        for (Candidat candidat : candidats()) {
            SoldeYango solde;
            try {
                // Lecture Yango hors transaction SQL.
                solde = yango.lireSolde(candidat.yangoDriverId());
            } catch (YangoApiException e) {
                LOG.warn("Solde Yango illisible pour {} : retenue reportée ({})", candidat.chauffeurId(), e.getMessage());
                continue;
            }
            long montant = RegleCredit.montantRetenue(candidat.du(), solde.solde(), solde.soldeBloque(),
                    conf.plancher(), conf.minimum());
            if (montant == 0) {
                continue;
            }
            Boolean planifiee = transaction.execute(s -> planifier(candidat, montant, solde));
            if (Boolean.TRUE.equals(planifiee)) {
                planifiees++;
            }
        }
        return planifiees;
    }

    private boolean planifier(Candidat candidat, long montant, SoldeYango solde) {
        journal.verrouillerSolde(candidat.chauffeurId());
        if (retenues.enCours(candidat.chauffeurId())) {
            return false;
        }
        // Le dû a pu baisser depuis la lecture (remboursement en espèces entre-temps).
        long duActuel = du(candidat.chauffeurId());
        long montantFinal = Math.min(montant, duActuel);
        if (montantFinal < conf.minimum()) {
            return false;
        }
        UUID retenueId = UUID.randomUUID();
        UUID operation = operations.planifierEcriture(TypeOperationYango.RETENUE, candidat.chauffeurId(),
                retenueId.toString(),
                EcritureSoldeYango.retenue(candidat.yangoDriverId(), montantFinal, conf.plancher(),
                        "Remboursement avance partenaire"),
                CreditServiceImpl.SYSTEME);
        retenues.inserer(retenueId, candidat.chauffeurId(), montantFinal, solde.solde(), solde.soldeBloque(),
                conf.plancher(), operation);
        return true;
    }

    private List<Candidat> candidats() {
        return jdbc.sql("""
                        SELECT c.id, c.yango_driver_id, SUM(e.montant - e.montant_rembourse) AS du
                          FROM chauffeur c
                          JOIN avance a ON a.chauffeur_id = c.id
                          JOIN echeance e ON e.avance_id = a.id
                         WHERE c.retenue_autorisee AND c.yango_driver_id IS NOT NULL
                           AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')
                           AND e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                           AND e.date_echeance <= :limite
                           AND NOT EXISTS (SELECT 1 FROM retenue r WHERE r.chauffeur_id = c.id AND r.statut = 'EN_COURS')
                         GROUP BY c.id, c.yango_driver_id
                        """)
                .param("limite", Timestamp.from(horloge.instant().plus(conf.anticipation())))
                .query((rs, i) -> new Candidat(rs.getObject("id", UUID.class), rs.getString("yango_driver_id"),
                        rs.getLong("du")))
                .list();
    }

    private long du(UUID chauffeurId) {
        Instant limite = horloge.instant().plus(conf.anticipation());
        return jdbc.sql("""
                        SELECT COALESCE(SUM(e.montant - e.montant_rembourse), 0)
                          FROM echeance e JOIN avance a ON a.id = e.avance_id
                         WHERE a.chauffeur_id = :c
                           AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')
                           AND e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                           AND e.date_echeance <= :limite
                        """)
                .param("c", chauffeurId).param("limite", Timestamp.from(limite)).query(Long.class).single();
    }
}
