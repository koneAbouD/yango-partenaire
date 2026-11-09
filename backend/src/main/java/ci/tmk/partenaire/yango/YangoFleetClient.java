package ci.tmk.partenaire.yango;

import java.util.List;

/**
 * Accès à la Fleet API. Deux implémentations : HTTP et « saisie manuelle » (repli si la clé API n'a pas le
 * droit d'écrire des transactions, section 3.3). Les montants sont en XOF entiers.
 */
public interface YangoFleetClient {

    /** {@code POST /v1/parks/driver-profiles/list}, paginé par limit/offset. */
    PageProfilsChauffeurs listerProfilsChauffeurs(RequeteProfilsChauffeurs requete);

    /** {@code POST /v1/parks/orders/list}, filtré sur {@code ended_at}, 50 par page maximum. */
    Page<CommandeYango> listerCommandes(RequetePeriode requete);

    /** {@code POST /v2/parks/transactions/list}, filtré sur {@code event_at}, 1 000 par page maximum. */
    Page<TransactionParcYango> listerTransactionsParc(RequetePeriode requete);

    /** {@code GET /v1/parks/driver-work-rules}. */
    List<RegleTravailYango> listerReglesTravail();

    /** {@code POST /v2/parks/transactions/categories/list}. */
    List<CategorieTransactionYango> listerCategoriesTransactions();

    /** {@code GET /v1/parks/contractors/blocked-balance}. */
    SoldeYango lireSolde(String yangoDriverId);

    /**
     * {@code POST /v3/parks/driver-profiles/transactions}. Le jeton d'idempotence est obligatoire : une relance
     * avec le même jeton ne crée jamais une seconde transaction.
     */
    ResultatTransactionYango ecrireSurSolde(EcritureSoldeYango ecriture, String jetonIdempotence);

    /** {@code GET /v3/parks/driver-profiles/transactions/status}. */
    ResultatTransactionYango statutTransaction(String yangoDriverId, String transactionId, int version);
}
