package ci.tmk.partenaire.chauffeur.internal;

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
class JobsChauffeur {

    private static final Logger LOG = LoggerFactory.getLogger(JobsChauffeur.class);

    private final SynchronisationChauffeurs synchronisation;

    JobsChauffeur(SynchronisationChauffeurs synchronisation) {
        this.synchronisation = synchronisation;
    }

    @Scheduled(cron = "${yango.jobs.chauffeurs-incremental-cron:0 */15 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-chauffeurs", lockAtMostFor = "PT14M")
    void incrementale() {
        executer(false);
    }

    @Scheduled(cron = "${yango.jobs.chauffeurs-complet-cron:0 0 1 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-chauffeurs", lockAtMostFor = "PT1H")
    void complete() {
        executer(true);
    }

    @Async
    @EventListener(condition = "#demande.flux().name() == 'CHAUFFEURS'")
    void surDemande(SynchronisationDemandee demande) {
        executer(demande.complete());
    }

    private void executer(boolean complete) {
        try {
            synchronisation.synchroniser(complete);
        } catch (YangoApiException e) {
            LOG.warn("Synchronisation des chauffeurs non aboutie : {}", e.getMessage());
        }
    }
}
