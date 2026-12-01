package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.JetonIdempotence;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.domain.yango.VehiculeDuParc;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.VehiculeParcRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.RechercheVehiculeService;

/**
 * Véhicules du parc vus du back-office (ADR 0023) : liste de la copie locale, ajout d'un véhicule créé chez Yango
 * et, si un chauffeur est choisi, lié à lui comme par un changement de véhicule. Appels Yango directs, hors
 * transaction : aucun argent n'est en jeu et le gestionnaire attend la réponse.
 */
public class GererVehiculesParcUseCase {

    /** Résultats renvoyés par défaut par une recherche. */
    static final int LIMITE = 200;

    /** Plafond d'une liste (la liste du back-office charge tout le parc d'un coup). */
    static final int LIMITE_MAX = 500;

    private final VehiculeParcRepository parc;
    private final RechercheVehiculeService recherche;
    private final YangoFleetClient yango;
    private final ChangerVehiculeUseCase changement;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public GererVehiculesParcUseCase(VehiculeParcRepository parc, RechercheVehiculeService recherche,
                                     YangoFleetClient yango, ChangerVehiculeUseCase changement, AuditRepository audit,
                                     ExecuteurTransactionnel transaction, Clock horloge) {
        this.parc = parc;
        this.recherche = recherche;
        this.yango = yango;
        this.changement = changement;
        this.audit = audit;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public List<VehiculeDuParc> lister(String texte) {
        return lister(texte, LIMITE);
    }

    /** @param limite ramenée entre 1 et {@link #LIMITE_MAX} */
    public List<VehiculeDuParc> lister(String texte, int limite) {
        int borne = Math.min(Math.max(limite, 1), LIMITE_MAX);
        return transaction.executer(() -> parc.rechercher(texte, borne));
    }

    /**
     * @param chauffeurId chauffeur à qui lier le véhicule, ou {@code null}
     * @return le véhicule créé (identifiant Yango, plaque normalisée)
     */
    public VehiculeParcYango ajouter(VehiculeACreer saisie, UUID chauffeurId, String par) {
        VehiculeACreer v = VehiculeACreer.saisi(saisie.marque(), saisie.modele(), saisie.annee(), saisie.couleur(),
                saisie.immatriculation(), saisie.boite(), Year.now(horloge.withZone(Horaires.FUSEAU_METIER)));
        String yangoCarId;
        try {
            recherche.parPlaque(v.immatriculation()).ifPresent(existant -> {
                throw new ExceptionMetier("VEHICULE_EXISTANT", "Ce véhicule est déjà dans le parc : "
                        + libelle(existant) + ". Liez-le depuis la fiche du chauffeur.");
            });
            // Un même véhicule saisi deux fois (double clic, nouvel essai) ne crée qu'un véhicule chez Yango.
            yangoCarId = yango.creerVehicule(v, JetonIdempotence.pour(TypeOperationYango.CREATION_VEHICULE,
                    "parc-" + v.immatriculation(), 0));
        } catch (SaisieManuelleRequiseException e) {
            throw new ExceptionMetier("VEHICULE_MANUEL",
                    "La création de véhicule se fait pour le moment dans le Control room de Yango.");
        } catch (YangoApiException e) {
            throw e.transitoire()
                    ? new ExceptionMetier("YANGO_INDISPONIBLE", "Yango ne répond pas. Réessayez dans quelques minutes.")
                    : new ExceptionMetier("VEHICULE_REFUSE", "Yango a refusé le véhicule : " + e.getMessage());
        }
        VehiculeParcYango cree = new VehiculeParcYango(yangoCarId, v.immatriculation(), v.marque(), v.modele(),
                v.annee(), v.couleur().name(), "working");
        Instant maintenant = horloge.instant();
        transaction.executer(() -> {
            parc.enregistrer(List.of(cree), maintenant);
            audit.tracer(par, "VEHICULE_AJOUTE", "vehicule:" + yangoCarId, null,
                    Map.of("immatriculation", v.immatriculation(), "marque", v.marque(), "modele", v.modele()));
        });
        if (chauffeurId != null) {
            // Le véhicule est maintenant dans la copie locale : le changement de véhicule le trouve et le lie.
            changement.affecter(chauffeurId, v.immatriculation(), par);
        }
        return cree;
    }

    private static String libelle(VehiculeParcYango v) {
        String nom = ((v.marque() == null ? "" : v.marque()) + " " + (v.modele() == null ? "" : v.modele())).trim();
        return (nom.isEmpty() ? "" : nom + " ") + v.immatriculation();
    }
}
