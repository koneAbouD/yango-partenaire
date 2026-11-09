package ci.tmk.partenaire.yango.internal;

import java.util.List;

import ci.tmk.partenaire.yango.CategorieTransactionYango;
import ci.tmk.partenaire.yango.CommandeYango;
import ci.tmk.partenaire.yango.Page;
import ci.tmk.partenaire.yango.RequetePeriode;
import ci.tmk.partenaire.yango.TransactionParcYango;
import ci.tmk.partenaire.yango.EcritureSoldeYango;
import ci.tmk.partenaire.yango.PageProfilsChauffeurs;
import ci.tmk.partenaire.yango.RegleTravailYango;
import ci.tmk.partenaire.yango.RequeteProfilsChauffeurs;
import ci.tmk.partenaire.yango.ResultatTransactionYango;
import ci.tmk.partenaire.yango.SaisieManuelleRequiseException;
import ci.tmk.partenaire.yango.SoldeYango;
import ci.tmk.partenaire.yango.YangoFleetClient;

/**
 * Repli « saisie manuelle » (section 3.3) : les lectures passent toujours par l'API, les écritures sur le
 * solde sont faites par le gestionnaire dans le Control room puis confirmées avec leur référence.
 */
class ManuelYangoFleetClient implements YangoFleetClient {

    private final YangoFleetClient lectures;

    ManuelYangoFleetClient(YangoFleetClient lectures) {
        this.lectures = lectures;
    }

    @Override
    public PageProfilsChauffeurs listerProfilsChauffeurs(RequeteProfilsChauffeurs requete) {
        return lectures.listerProfilsChauffeurs(requete);
    }

    @Override
    public Page<CommandeYango> listerCommandes(RequetePeriode requete) {
        return lectures.listerCommandes(requete);
    }

    @Override
    public Page<TransactionParcYango> listerTransactionsParc(RequetePeriode requete) {
        return lectures.listerTransactionsParc(requete);
    }

    @Override
    public List<RegleTravailYango> listerReglesTravail() {
        return lectures.listerReglesTravail();
    }

    @Override
    public List<CategorieTransactionYango> listerCategoriesTransactions() {
        return lectures.listerCategoriesTransactions();
    }

    @Override
    public SoldeYango lireSolde(String yangoDriverId) {
        return lectures.lireSolde(yangoDriverId);
    }

    @Override
    public ResultatTransactionYango ecrireSurSolde(EcritureSoldeYango ecriture, String jetonIdempotence) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public ResultatTransactionYango statutTransaction(String yangoDriverId, String transactionId, int version) {
        throw new SaisieManuelleRequiseException();
    }
}
