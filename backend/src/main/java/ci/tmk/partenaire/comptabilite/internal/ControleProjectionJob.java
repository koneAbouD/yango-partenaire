package ci.tmk.partenaire.comptabilite.internal;

import java.util.List;

import ci.tmk.partenaire.comptabilite.EcartSolde;
import ci.tmk.partenaire.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.comptabilite.JournalComptable;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Contrôle nocturne : {@code solde_chauffeur} doit être égal à la somme du journal (section 4.5). */
@Component
class ControleProjectionJob {

    private static final Logger LOG = LoggerFactory.getLogger(ControleProjectionJob.class);

    private final JournalComptable journal;
    private final ApplicationEventPublisher evenements;

    ControleProjectionJob(JournalComptable journal, ApplicationEventPublisher evenements) {
        this.journal = journal;
        this.evenements = evenements;
    }

    @Scheduled(cron = "${comptabilite.jobs.controle-projection-cron:0 0 4 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "controle-projection-solde", lockAtMostFor = "PT30M")
    void controler() {
        List<EcartSolde> ecarts = journal.controlerProjection();
        if (ecarts.isEmpty()) {
            LOG.info("Contrôle solde_chauffeur : aucun écart");
            return;
        }
        LOG.error("Contrôle solde_chauffeur : {} écart(s) détecté(s) : {}", ecarts.size(), ecarts);
        evenements.publishEvent(new EcartsSoldeDetectes(ecarts));
    }
}
