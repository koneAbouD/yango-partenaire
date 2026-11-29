package ci.tmk.partenaire.application.ports.yango;

import java.util.List;

import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeurYango;
import ci.tmk.partenaire.application.domain.chauffeur.ModificationChauffeur;
import ci.tmk.partenaire.application.domain.prospection.ProfilChauffeurACreer;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.CategorieTransactionYango;
import ci.tmk.partenaire.application.domain.yango.CommandeYango;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.Page;
import ci.tmk.partenaire.application.domain.yango.PageProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.DetailVehiculeYango;
import ci.tmk.partenaire.application.domain.yango.ModificationVehicule;
import ci.tmk.partenaire.application.domain.yango.PageVehiculesParc;
import ci.tmk.partenaire.application.domain.yango.RegleTravailYango;
import ci.tmk.partenaire.application.domain.yango.RequetePeriode;
import ci.tmk.partenaire.application.domain.yango.RequeteProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.ResultatTransactionYango;
import ci.tmk.partenaire.application.domain.yango.SoldeYango;
import ci.tmk.partenaire.application.domain.yango.TransactionParcYango;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;

/**
 * Accès à la Fleet API. Deux implémentations : HTTP et « saisie manuelle » (repli si la clé API n'a pas le
 * droit d'écrire des transactions, section 3.3). Les montants sont en XOF entiers.
 */
public interface YangoFleetClient {

    /** {@code POST /v1/parks/driver-profiles/list}, paginé par limit/offset. */
    PageProfilsChauffeurs listerProfilsChauffeurs(RequeteProfilsChauffeurs requete);

    /**
     * {@code POST /v1/parks/cars/list} avec une recherche texte (une plaque, par exemple), 100 véhicules au plus.
     * La recherche de Yango est large : à l'appelant de filtrer sur la correspondance exacte.
     */
    List<VehiculeParcYango> rechercherVehicules(String texte);

    /** Une page des véhicules du parc ({@code POST /v1/parks/cars/list} sans recherche). */
    PageVehiculesParc listerVehicules(int limite, int offset);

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

    /**
     * {@code POST /v2/parks/contractors/driver-profile} : crée le profil d'un chauffeur inscrit par un prospecteur.
     *
     * @return identifiant Yango du chauffeur ({@code contractor_profile_id})
     */
    String creerProfilChauffeur(ProfilChauffeurACreer profil, String jetonIdempotence);

    /**
     * Change la règle de travail (commission) d'un chauffeur : {@code GET} puis {@code PUT
     * /v2/parks/contractors/driver-profile}, l'API n'acceptant que le profil complet. Rejouer l'appel avec la
     * même règle est sans effet.
     */
    void changerRegleTravail(String yangoDriverId, String workRuleId);

    /**
     * Modifie l'identité d'un chauffeur (ADR 0026) : {@code GET} puis {@code PUT /v2/parks/contractors/driver-profile},
     * seuls les champs renseignés de {@code modification} remplacent ceux du profil ; le reste (compte, règle de
     * travail, statut, champs que l'application ne gère pas) est renvoyé tel que Yango l'a donné. Rejouable.
     */
    void modifierProfilChauffeur(String yangoDriverId, ModificationChauffeur modification);

    /** {@code GET /v2/parks/contractors/driver-profile} : identité du chauffeur ({@code person}), ADR 0032. */
    IdentiteChauffeurYango lireIdentiteChauffeur(String yangoDriverId);

    /** {@code DELETE /v1/parks/driver-profiles/car-bindings} : détache le véhicule du chauffeur. */
    /**
     * Crée un véhicule dans le parc ({@code POST /v2/parks/vehicles/car}), idempotent par le jeton.
     *
     * @return identifiant Yango du véhicule ({@code vehicle_id})
     */
    String creerVehicule(VehiculeACreer vehicule, String jetonIdempotence);

    void detacherVehicule(String yangoDriverId, String yangoCarId);

    /**
     * {@code GET /v2/parks/vehicles/car} : le véhicule tel que Yango le décrit (ADR 0031). Véhicule inconnu :
     * {@link ci.tmk.partenaire.application.exception.YangoApiException} de statut 404.
     */
    DetailVehiculeYango lireVehicule(String yangoCarId);

    /**
     * Modifie un véhicule du parc : {@code GET} puis {@code PUT /v2/parks/vehicles/car} du corps complet, où seuls
     * les champs non nuls de {@code modification} sont remplacés. Idempotent, rejouable sans jeton.
     */
    void modifierVehicule(String yangoCarId, ModificationVehicule modification);

    /** {@code PUT /v1/parks/driver-profiles/car-bindings} : lie le véhicule au chauffeur. */
    void lierVehicule(String yangoDriverId, String yangoCarId);

    /** {@code GET /v3/parks/driver-profiles/transactions/status}. */
    ResultatTransactionYango statutTransaction(String yangoDriverId, String transactionId, int version);
}
