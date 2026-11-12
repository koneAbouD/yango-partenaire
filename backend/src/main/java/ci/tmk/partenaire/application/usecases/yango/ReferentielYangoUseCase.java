package ci.tmk.partenaire.application.usecases.yango;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import ci.tmk.partenaire.application.domain.yango.CategorieParametree;
import ci.tmk.partenaire.application.domain.yango.CategorieTransactionYango;
import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.RegleTravailYango;
import ci.tmk.partenaire.application.domain.yango.UsageCategorie;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.ReferentielYangoRepository;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de travail et catégories de transactions : synchronisation depuis Yango (upsert, rejouable),
 * consultation et paramétrage de l'usage d'une catégorie (jamais écrasé par la synchronisation).
 */
public class ReferentielYangoUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ReferentielYangoUseCase.class);

    private final YangoFleetClient yango;
    private final ReferentielYangoRepository referentiel;
    private final SyncEtatRepository syncEtat;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public ReferentielYangoUseCase(YangoFleetClient yango, ReferentielYangoRepository referentiel,
                                   SyncEtatRepository syncEtat, ExecuteurTransactionnel transaction, Clock horloge) {
        this.yango = yango;
        this.referentiel = referentiel;
        this.syncEtat = syncEtat;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public int synchroniserReglesTravail() {
        Instant debut = horloge.instant();
        try {
            List<RegleTravailYango> regles = yango.listerReglesTravail();
            transaction.executer(() -> referentiel.remplacerReglesTravail(regles));
            syncEtat.enregistrerSucces(FluxSync.REGLES_TRAVAIL, debut, horloge.instant(), null, horloge.instant());
            return regles.size();
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.REGLES_TRAVAIL, e.getMessage(), horloge.instant());
            LOG.warn("Synchronisation des règles de travail en échec : {}", e.getMessage());
            throw e;
        }
    }

    public int synchroniserCategories() {
        Instant debut = horloge.instant();
        try {
            List<CategorieTransactionYango> categories = yango.listerCategoriesTransactions();
            transaction.executer(() -> referentiel.enregistrerCategories(categories));
            syncEtat.enregistrerSucces(FluxSync.CATEGORIES, debut, horloge.instant(), null, horloge.instant());
            return categories.size();
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.CATEGORIES, e.getMessage(), horloge.instant());
            LOG.warn("Synchronisation des catégories en échec : {}", e.getMessage());
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<RegleTravailYango> reglesTravail() {
        return referentiel.reglesTravail();
    }

    @Transactional(readOnly = true)
    public List<CategorieParametree> categories() {
        return referentiel.categories();
    }

    @Transactional
    public void definirUsage(String categorieId, UsageCategorie usage) {
        if (!referentiel.definirUsage(categorieId, usage)) {
            throw new RessourceIntrouvableException("Catégorie de transaction Yango", categorieId);
        }
    }
}
