package ci.tmk.partenaire.application.usecases.activite;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import ci.tmk.partenaire.application.domain.activite.BilanActivite;
import ci.tmk.partenaire.application.domain.activite.JourneeTouchee;
import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.yango.CommandeYango;
import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.Page;
import ci.tmk.partenaire.application.domain.yango.ParametresSynchronisation;
import ci.tmk.partenaire.application.domain.yango.RequetePeriode;
import ci.tmk.partenaire.application.domain.yango.TransactionParcYango;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.ActiviteRepository;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Synchronisation rejouable des commandes et des transactions du parc (section 3.5), puis recalcul des
 * journées touchées d'{@code activite_journaliere}.
 */
public class SynchroniserActiviteUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(SynchroniserActiviteUseCase.class);
    private static final int PAGE_COMMANDES = 50;
    private static final int PAGE_TRANSACTIONS = 1000;

    private final YangoFleetClient yango;
    private final ActiviteRepository activite;
    private final SyncEtatRepository syncEtat;
    private final ExecuteurTransactionnel transaction;
    private final ParametresSynchronisation conf;
    private final Clock horloge;

    public SynchroniserActiviteUseCase(YangoFleetClient yango, ActiviteRepository activite, SyncEtatRepository syncEtat,
                                       ExecuteurTransactionnel transaction, ParametresSynchronisation conf, Clock horloge) {
        this.yango = yango;
        this.activite = activite;
        this.syncEtat = syncEtat;
        this.transaction = transaction;
        this.conf = conf;
        this.horloge = horloge;
    }

    /** Toutes les 15 min : fenêtre glissante [maintenant − 3 h, maintenant[. */
    public BilanActivite incrementale() {
        Instant fin = horloge.instant();
        return executer(fin.minus(conf.fenetreActivite()), fin);
    }

    /** Chaque nuit : la journée de la veille (heure d'Abidjan) en entier. */
    public BilanActivite rattrapageVeille() {
        LocalDate hier = LocalDate.ofInstant(horloge.instant(), Horaires.FUSEAU_METIER).minusDays(1);
        return executer(hier.atStartOfDay(Horaires.FUSEAU_METIER).toInstant(),
                hier.plusDays(1).atStartOfDay(Horaires.FUSEAU_METIER).toInstant());
    }

    public BilanActivite executer(Instant debut, Instant fin) {
        Set<JourneeTouchee> touchees = new HashSet<>();
        int commandes = synchroniserCommandes(debut, fin, touchees);
        int transactions = synchroniserTransactions(debut, fin, touchees);
        transaction.executer(() -> touchees.forEach(j -> activite.recalculerJournee(j.yangoDriverId(), j.date())));
        BilanActivite bilan = new BilanActivite(commandes, transactions, touchees.size());
        LOG.info("Synchronisation de l'activité [{} ; {}[ : {}", debut, fin, bilan);
        return bilan;
    }

    private int synchroniserCommandes(Instant debut, Instant fin, Set<JourneeTouchee> touchees) {
        int total = 0;
        String curseur = null;
        try {
            do {
                Page<CommandeYango> page = yango.listerCommandes(new RequetePeriode(debut, fin, curseur, PAGE_COMMANDES));
                transaction.executer(() -> page.elements().forEach(activite::enregistrerCommande));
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
            syncEtat.enregistrerErreur(FluxSync.COMMANDES, e.getMessage(), horloge.instant());
            throw e;
        }
        syncEtat.enregistrerSucces(FluxSync.COMMANDES, debut, fin, null, horloge.instant());
        return total;
    }

    private int synchroniserTransactions(Instant debut, Instant fin, Set<JourneeTouchee> touchees) {
        int total = 0;
        String curseur = null;
        try {
            do {
                Page<TransactionParcYango> page = yango.listerTransactionsParc(
                        new RequetePeriode(debut, fin, curseur, PAGE_TRANSACTIONS));
                transaction.executer(() -> page.elements().forEach(activite::enregistrerTransaction));
                for (TransactionParcYango t : page.elements()) {
                    if (t.yangoDriverId() != null && t.eventAt() != null) {
                        touchees.add(new JourneeTouchee(t.yangoDriverId(), jour(t.eventAt())));
                    }
                }
                total += page.elements().size();
                curseur = page.curseurSuivant();
            } while (curseur != null);
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.TRANSACTIONS, e.getMessage(), horloge.instant());
            throw e;
        }
        syncEtat.enregistrerSucces(FluxSync.TRANSACTIONS, debut, fin, null, horloge.instant());
        return total;
    }

    private static LocalDate jour(Instant instant) {
        return LocalDate.ofInstant(instant, Horaires.FUSEAU_METIER);
    }
}
