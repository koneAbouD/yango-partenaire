package ci.tmk.partenaire.yango.internal;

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

/** Jobs planifiés du module Yango ; horaires en configuration ({@code yango.jobs.*}). */
@Component
class JobsYango {

    private static final Logger LOG = LoggerFactory.getLogger(JobsYango.class);

    private final TraitementOutboxYango outbox;
    private final ReferentielYangoService referentiel;

    JobsYango(TraitementOutboxYango outbox, ReferentielYangoService referentiel) {
        this.outbox = outbox;
        this.referentiel = referentiel;
    }

    @Scheduled(fixedDelayString = "${yango.jobs.envoi-intervalle:PT5S}")
    @SchedulerLock(name = "yango-envoi-operations", lockAtMostFor = "PT5M")
    void envoyerOperations() {
        outbox.envoyerOperationsEnAttente();
    }

    @Scheduled(fixedDelayString = "${yango.jobs.verification-intervalle:PT5S}")
    @SchedulerLock(name = "yango-verification-operations", lockAtMostFor = "PT5M")
    void verifierOperations() {
        outbox.verifierOperationsEnCours();
    }

    @Scheduled(cron = "${yango.jobs.referentiel-cron:0 30 1 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "yango-referentiel", lockAtMostFor = "PT15M")
    void synchroniserReferentiel() {
        try {
            referentiel.synchroniserReglesTravail();
            referentiel.synchroniserCategories();
        } catch (YangoApiException e) {
            LOG.warn("Référentiel Yango non synchronisé : {}", e.getMessage());
        }
    }

    @Async
    @EventListener
    void surDemande(SynchronisationDemandee demande) {
        try {
            if (demande.flux() == FluxSync.REGLES_TRAVAIL) {
                referentiel.synchroniserReglesTravail();
            } else if (demande.flux() == FluxSync.CATEGORIES) {
                referentiel.synchroniserCategories();
            }
        } catch (YangoApiException e) {
            LOG.warn("Synchronisation {} demandée par {} en échec : {}", demande.flux(), demande.demandeePar(),
                    e.getMessage());
        }
    }
}
