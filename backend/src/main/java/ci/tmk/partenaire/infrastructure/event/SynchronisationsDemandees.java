package ci.tmk.partenaire.infrastructure.event;

import ci.tmk.partenaire.application.domain.yango.SynchronisationDemandee;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.usecases.activite.SynchroniserActiviteUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.SynchroniserChauffeursUseCase;
import ci.tmk.partenaire.application.usecases.yango.ReferentielYangoUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Synchronisation forcée par un administrateur, exécutée en arrière-plan. */
@Component
class SynchronisationsDemandees {

    private static final Logger LOG = LoggerFactory.getLogger(SynchronisationsDemandees.class);

    private final SynchroniserChauffeursUseCase chauffeurs;
    private final ReferentielYangoUseCase referentiel;
    private final SynchroniserActiviteUseCase activite;

    SynchronisationsDemandees(SynchroniserChauffeursUseCase chauffeurs, ReferentielYangoUseCase referentiel,
                              SynchroniserActiviteUseCase activite) {
        this.chauffeurs = chauffeurs;
        this.referentiel = referentiel;
        this.activite = activite;
    }

    @Async
    @EventListener
    void surDemande(SynchronisationDemandee demande) {
        try {
            switch (demande.flux()) {
                case CHAUFFEURS -> chauffeurs.executer(demande.complete());
                case REGLES_TRAVAIL -> referentiel.synchroniserReglesTravail();
                case CATEGORIES -> referentiel.synchroniserCategories();
                case COMMANDES, TRANSACTIONS -> {
                    if (demande.complete()) {
                        activite.rattrapageVeille();
                    } else {
                        activite.incrementale();
                    }
                }
            }
        } catch (YangoApiException e) {
            LOG.warn("Synchronisation {} demandée par {} en échec : {}", demande.flux(), demande.demandeePar(),
                    e.getMessage());
        }
    }
}
