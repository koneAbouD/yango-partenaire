package ci.tmk.partenaire.infrastructure.scheduler;

import ci.tmk.partenaire.infrastructure.config.properties.YangoProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Au démarrage du backend, les listes locales sont remises à jour depuis Yango (ADR 0021) : référentiel (règles de
 * travail, catégories), chauffeurs (synchronisation complète, avec leur véhicule) puis véhicules du parc.
 * <p>
 * Lancé dans un fil à part une fois l'application prête : le démarrage n'attend pas Yango, et une Fleet API
 * injoignable ne l'empêche pas. Les jobs passent par le {@link YangoScheduler} et ses verrous ShedLock : une autre
 * instance déjà en train de synchroniser n'est pas doublée. Désactivable par
 * {@code yango.synchronisation.au-demarrage} (et avec tous les jobs par {@code app.jobs.enabled}).
 */
@Component
@ConditionalOnProperty(name = "app.jobs.enabled", havingValue = "true", matchIfMissing = true)
class SynchronisationAuDemarrage {

    private static final Logger LOG = LoggerFactory.getLogger(SynchronisationAuDemarrage.class);

    private final YangoScheduler jobs;
    private final YangoProperties proprietes;

    SynchronisationAuDemarrage(YangoScheduler jobs, YangoProperties proprietes) {
        this.jobs = jobs;
        this.proprietes = proprietes;
    }

    @EventListener(ApplicationReadyEvent.class)
    void lancer() {
        if (!proprietes.synchronisation().auDemarrage()) {
            LOG.info("Synchronisation Yango au démarrage désactivée");
            return;
        }
        Thread.ofVirtual().name("sync-yango-demarrage").start(this::synchroniser);
    }

    void synchroniser() {
        LOG.info("Synchronisation Yango au démarrage : référentiel, chauffeurs, véhicules du parc");
        try {
            jobs.synchroniserReferentiel();
            jobs.chauffeursComplet();
            jobs.vehiculesParc();
            LOG.info("Synchronisation Yango au démarrage terminée");
        } catch (RuntimeException e) {
            // Les jobs absorbent déjà les erreurs Yango ; ceci couvre le reste (base indisponible…).
            LOG.error("Synchronisation Yango au démarrage interrompue", e);
        }
    }
}
