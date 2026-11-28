package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Instant;

import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.PageVehiculesParc;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import ci.tmk.partenaire.application.ports.persistence.VehiculeParcRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Copie complète des véhicules du parc Yango ({@code cars/list}, page par page) : chaque véhicule lu est inséré ou
 * mis à jour ; ceux qui n'ont pas été revus, retirés du parc chez Yango, sont supprimés (ADR 0021). Appels Yango
 * hors transaction, une transaction courte par page.
 */
public class SynchroniserVehiculesUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(SynchroniserVehiculesUseCase.class);

    private final YangoFleetClient yango;
    private final VehiculeParcRepository vehicules;
    private final SyncEtatRepository syncEtat;
    private final ExecuteurTransactionnel transaction;
    private final int taillePage;
    private final Clock horloge;

    public SynchroniserVehiculesUseCase(YangoFleetClient yango, VehiculeParcRepository vehicules,
                                        SyncEtatRepository syncEtat, ExecuteurTransactionnel transaction,
                                        int taillePage, Clock horloge) {
        this.yango = yango;
        this.vehicules = vehicules;
        this.syncEtat = syncEtat;
        this.transaction = transaction;
        this.taillePage = taillePage;
        this.horloge = horloge;
    }

    /** @return le nombre de véhicules lus chez Yango */
    public int executer() {
        Instant debut = horloge.instant();
        int lus = 0;
        try {
            for (int offset = 0; ; offset += taillePage) {
                PageVehiculesParc page = yango.listerVehicules(taillePage, offset);
                transaction.executer(() -> vehicules.enregistrer(page.vehicules(), debut));
                lus += page.vehicules().size();
                if (page.vehicules().size() < taillePage || lus >= page.total()) {
                    break;
                }
            }
        } catch (YangoApiException e) {
            // Lecture interrompue : rien n'est retiré, la copie locale reste celle d'avant.
            syncEtat.enregistrerErreur(FluxSync.VEHICULES, e.getMessage(), horloge.instant());
            LOG.warn("Synchronisation des véhicules interrompue après {} véhicules : {}", lus, e.getMessage());
            throw e;
        }
        int total = lus;
        int retires = transaction.executer(() -> {
            int n = vehicules.retirerNonVusDepuis(debut);
            syncEtat.enregistrerSucces(FluxSync.VEHICULES, debut, horloge.instant(), null, horloge.instant());
            return n;
        });
        LOG.info("Synchronisation des véhicules du parc : {} lus, {} retirés", total, retires);
        return total;
    }
}
