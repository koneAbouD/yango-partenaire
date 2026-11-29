package ci.tmk.partenaire.infrastructure.yango;

import java.util.List;

import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeurYango;
import ci.tmk.partenaire.application.domain.chauffeur.ModificationChauffeur;
import ci.tmk.partenaire.application.domain.prospection.ProfilChauffeurACreer;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.DetailVehiculeYango;
import ci.tmk.partenaire.application.domain.yango.ModificationVehicule;
import ci.tmk.partenaire.application.domain.yango.CategorieTransactionYango;
import ci.tmk.partenaire.application.domain.yango.CommandeYango;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.Page;
import ci.tmk.partenaire.application.domain.yango.PageProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.PageVehiculesParc;
import ci.tmk.partenaire.application.domain.yango.RegleTravailYango;
import ci.tmk.partenaire.application.domain.yango.RequetePeriode;
import ci.tmk.partenaire.application.domain.yango.RequeteProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.ResultatTransactionYango;
import ci.tmk.partenaire.application.domain.yango.SoldeYango;
import ci.tmk.partenaire.application.domain.yango.TransactionParcYango;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;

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
    public List<VehiculeParcYango> rechercherVehicules(String texte) {
        return lectures.rechercherVehicules(texte);
    }

    @Override
    public PageVehiculesParc listerVehicules(int limite, int offset) {
        return lectures.listerVehicules(limite, offset);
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
    public String creerProfilChauffeur(ProfilChauffeurACreer profil, String jetonIdempotence) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public String creerVehicule(VehiculeACreer vehicule, String jetonIdempotence) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public void changerRegleTravail(String yangoDriverId, String workRuleId) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public void modifierProfilChauffeur(String yangoDriverId, ModificationChauffeur modification) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public IdentiteChauffeurYango lireIdentiteChauffeur(String yangoDriverId) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public DetailVehiculeYango lireVehicule(String yangoCarId) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public void modifierVehicule(String yangoCarId, ModificationVehicule modification) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public void detacherVehicule(String yangoDriverId, String yangoCarId) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public void lierVehicule(String yangoDriverId, String yangoCarId) {
        throw new SaisieManuelleRequiseException();
    }

    @Override
    public ResultatTransactionYango statutTransaction(String yangoDriverId, String transactionId, int version) {
        throw new SaisieManuelleRequiseException();
    }
}
