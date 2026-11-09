package ci.tmk.partenaire.activite.internal;

import ci.tmk.partenaire.yango.FluxSync;
import ci.tmk.partenaire.yango.SynchronisationDemandee;
import ci.tmk.partenaire.yango.YangoApiException;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class JobsActivite {

    private static final Logger LOG = LoggerFactory.getLogger(JobsActivite.class);

    private final SynchronisationActivite synchronisation;

    JobsActivite(SynchronisationActivite synchronisation) {
        this.synchronisation = synchronisation;
    }

    @Scheduled(cron = "${activite.jobs.incremental-cron:0 */15 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-activite", lockAtMostFor = "PT14M")
    void incrementale() {
        executer(false);
    }

    @Scheduled(cron = "${activite.jobs.rattrapage-cron:0 30 2 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-activite", lockAtMostFor = "PT1H")
    void rattrapage() {
        executer(true);
    }

    @Async
    @EventListener(condition = "#demande.flux().name() == 'COMMANDES' or #demande.flux().name() == 'TRANSACTIONS'")
    void surDemande(SynchronisationDemandee demande) {
        executer(demande.complete());
    }

    private void executer(boolean rattrapage) {
        try {
            if (rattrapage) {
                synchronisation.rattrapageVeille();
            } else {
                synchronisation.incrementale();
            }
        } catch (YangoApiException e) {
            LOG.warn("Synchronisation de l'activité non aboutie : {}", e.getMessage());
        }
    }
}
