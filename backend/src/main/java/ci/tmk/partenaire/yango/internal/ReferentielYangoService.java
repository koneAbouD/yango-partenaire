package ci.tmk.partenaire.yango.internal;

import java.time.Clock;
import java.util.List;

import ci.tmk.partenaire.commun.RessourceIntrouvableException;
import ci.tmk.partenaire.yango.CategorieTransactionYango;
import ci.tmk.partenaire.yango.FluxSync;
import ci.tmk.partenaire.yango.RegleTravailYango;
import ci.tmk.partenaire.yango.SyncEtatService;
import ci.tmk.partenaire.yango.UsageCategorie;
import ci.tmk.partenaire.yango.YangoApiException;
import ci.tmk.partenaire.yango.YangoFleetClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Copies locales des règles de travail et des catégories de transactions (upsert, rejouable).
 * L'{@code usage} d'une catégorie est paramétré par l'administrateur et n'est jamais écrasé.
 */
@Service
public class ReferentielYangoService {

    private static final Logger LOG = LoggerFactory.getLogger(ReferentielYangoService.class);

    public record CategorieParametree(String id, String nom, String groupe, boolean actif, UsageCategorie usage) {
    }

    private final YangoFleetClient client;
    private final JdbcClient jdbc;
    private final SyncEtatService syncEtat;
    private final TransactionTemplate transaction;
    private final Clock horloge;

    ReferentielYangoService(YangoFleetClient client, JdbcClient jdbc, SyncEtatService syncEtat,
                            TransactionTemplate transaction, Clock horloge) {
        this.client = client;
        this.jdbc = jdbc;
        this.syncEtat = syncEtat;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public int synchroniserReglesTravail() {
        var debut = horloge.instant();
        try {
            List<RegleTravailYango> regles = client.listerReglesTravail();
            transaction.executeWithoutResult(s -> {
                // Une règle disparue de Yango est conservée mais désactivée (elle peut être référencée).
                jdbc.sql("UPDATE regle_travail_yango SET actif = false, maj_le = now()").update();
                regles.forEach(r -> jdbc.sql("""
                                INSERT INTO regle_travail_yango (id, nom, actif) VALUES (:id, :nom, :actif)
                                ON CONFLICT (id) DO UPDATE SET nom = EXCLUDED.nom, actif = EXCLUDED.actif, maj_le = now()
                                """)
                        .param("id", r.id()).param("nom", r.nom()).param("actif", r.actif()).update());
            });
            syncEtat.enregistrerSucces(FluxSync.REGLES_TRAVAIL, debut, horloge.instant(), null);
            return regles.size();
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.REGLES_TRAVAIL, e.getMessage());
            LOG.warn("Synchronisation des règles de travail en échec : {}", e.getMessage());
            throw e;
        }
    }

    public int synchroniserCategories() {
        var debut = horloge.instant();
        try {
            List<CategorieTransactionYango> categories = client.listerCategoriesTransactions();
            transaction.executeWithoutResult(s -> categories.forEach(c -> jdbc.sql("""
                            INSERT INTO categorie_transaction_yango (id, nom, groupe, actif)
                            VALUES (:id, :nom, :groupe, :actif)
                            ON CONFLICT (id) DO UPDATE
                               SET nom = EXCLUDED.nom, groupe = EXCLUDED.groupe, actif = EXCLUDED.actif, maj_le = now()
                            """)
                    .param("id", c.id()).param("nom", c.nom()).param("groupe", c.groupe())
                    .param("actif", c.actif()).update()));
            syncEtat.enregistrerSucces(FluxSync.CATEGORIES, debut, horloge.instant(), null);
            return categories.size();
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.CATEGORIES, e.getMessage());
            LOG.warn("Synchronisation des catégories en échec : {}", e.getMessage());
            throw e;
        }
    }

    public List<RegleTravailYango> reglesTravail() {
        return jdbc.sql("SELECT id, nom, actif FROM regle_travail_yango ORDER BY nom")
                .query((rs, i) -> new RegleTravailYango(rs.getString("id"), rs.getString("nom"), rs.getBoolean("actif")))
                .list();
    }

    public List<CategorieParametree> categories() {
        return jdbc.sql("SELECT id, nom, groupe, actif, usage FROM categorie_transaction_yango ORDER BY groupe, nom")
                .query((rs, i) -> new CategorieParametree(rs.getString("id"), rs.getString("nom"),
                        rs.getString("groupe"), rs.getBoolean("actif"), UsageCategorie.valueOf(rs.getString("usage"))))
                .list();
    }

    public void definirUsage(String categorieId, UsageCategorie usage) {
        int lignes = jdbc.sql("UPDATE categorie_transaction_yango SET usage = :usage, maj_le = now() WHERE id = :id")
                .param("usage", usage.name()).param("id", categorieId).update();
        if (lignes == 0) {
            throw new RessourceIntrouvableException("Catégorie de transaction Yango", categorieId);
        }
    }
}
