package ci.tmk.partenaire.infrastructure.scheduler;

import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.usecases.activite.SynchroniserActiviteUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.SynchroniserChauffeursUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.SynchroniserVehiculesUseCase;
import ci.tmk.partenaire.application.usecases.yango.ReferentielYangoUseCase;
import ci.tmk.partenaire.application.usecases.yango.TraiterOutboxYangoUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Jobs liés à Yango : outbox, référentiels, chauffeurs, activité. Horaires en configuration. */
@Component
class YangoScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(YangoScheduler.class);

    private final TraiterOutboxYangoUseCase outbox;
    private final ReferentielYangoUseCase referentiel;
    private final SynchroniserChauffeursUseCase chauffeurs;
    private final SynchroniserActiviteUseCase activite;
    private final SynchroniserVehiculesUseCase vehicules;

    YangoScheduler(TraiterOutboxYangoUseCase outbox, ReferentielYangoUseCase referentiel,
                   SynchroniserChauffeursUseCase chauffeurs, SynchroniserActiviteUseCase activite,
                   SynchroniserVehiculesUseCase vehicules) {
        this.outbox = outbox;
        this.referentiel = referentiel;
        this.chauffeurs = chauffeurs;
        this.activite = activite;
        this.vehicules = vehicules;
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
        tenter("référentiel", () -> {
            referentiel.synchroniserReglesTravail();
            referentiel.synchroniserCategories();
        });
    }

    @Scheduled(cron = "${yango.jobs.chauffeurs-incremental-cron:0 */15 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-chauffeurs", lockAtMostFor = "PT14M")
    void chauffeursIncremental() {
        tenter("chauffeurs", () -> chauffeurs.executer(false));
    }

    @Scheduled(cron = "${yango.jobs.chauffeurs-complet-cron:0 0 1 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-chauffeurs", lockAtMostFor = "PT1H")
    void chauffeursComplet() {
        tenter("chauffeurs", () -> chauffeurs.executer(true));
    }

    @Scheduled(cron = "${yango.jobs.vehicules-cron:0 15 1 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-vehicules", lockAtMostFor = "PT30M")
    void vehiculesParc() {
        tenter("véhicules", vehicules::executer);
    }

    @Scheduled(cron = "${activite.jobs.incremental-cron:0 */15 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-activite", lockAtMostFor = "PT14M")
    void activiteIncrementale() {
        tenter("activité", activite::incrementale);
    }

    @Scheduled(cron = "${activite.jobs.rattrapage-cron:0 30 2 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "sync-activite", lockAtMostFor = "PT1H")
    void activiteRattrapage() {
        tenter("activité", activite::rattrapageVeille);
    }

    private static void tenter(String flux, Runnable synchronisation) {
        try {
            synchronisation.run();
        } catch (YangoApiException e) {
            LOG.warn("Synchronisation {} non aboutie : {}", flux, e.getMessage());
        }
    }
}
