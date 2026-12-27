package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import ci.tmk.partenaire.application.domain.chauffeur.ChangementVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.yango.Immatriculations;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.AlertesCompteService;
import ci.tmk.partenaire.application.services.RechercheVehiculeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Le chauffeur change de véhicule en saisissant la plaque d'un véhicule du parc (ADR 0016), ou la gestion lui en
 * affecte un depuis le back-office (ADR 0030). Chez Yango, l'ancien véhicule est d'abord détaché, puis le nouveau lié. Appels directs, hors transaction : aucun argent n'est en
 * jeu et le chauffeur attend la réponse. Si la liaison échoue, l'ancien véhicule est remis.
 */
public class ChangerVehiculeUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ChangerVehiculeUseCase.class);

    private final ChauffeurRepository chauffeurs;
    private final YangoFleetClient yango;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;
    private final AlertesCompteService alertes;
    private final RechercheVehiculeService recherche;
    private final int changementsParJour;

    public ChangerVehiculeUseCase(ChauffeurRepository chauffeurs, YangoFleetClient yango, AuditRepository audit,
                                  ExecuteurTransactionnel transaction, Clock horloge, AlertesCompteService alertes,
                                  RechercheVehiculeService recherche, int changementsParJour) {
        this.chauffeurs = chauffeurs;
        this.yango = yango;
        this.audit = audit;
        this.transaction = transaction;
        this.horloge = horloge;
        this.alertes = alertes;
        this.recherche = recherche;
        this.changementsParJour = changementsParJour;
    }

    /**
     * Changement demandé par le chauffeur dans l'application, plafonné sur 24 h. La gestion et le prospecteur, eux, ne
     * sont pas plafonnés.
     */
    public Vehicule parChauffeur(UUID chauffeurId, String plaque, String utilisateur) {
        int faits = transaction.executer(() -> chauffeurs.compterChangementsVehicule(chauffeurId,
                horloge.instant().minus(Duration.ofDays(1))));
        if (faits >= changementsParJour) {
            throw new ExceptionMetier("TROP_DE_CHANGEMENTS", "Vous avez déjà changé " + faits
                    + " fois de véhicule en 24 heures. Réessayez plus tard ou voyez votre gestionnaire.");
        }
        return executer(chauffeurId, plaque, utilisateur);
    }

    /**
     * Changement fait par le prospecteur du chauffeur (ADR 0024), ou par le chauffeur après {@link #parChauffeur}.
     *
     * @param plaque plaque saisie, espaces et tirets acceptés
     * @return le véhicule désormais lié
     */
    public Vehicule executer(UUID chauffeurId, String plaque, String utilisateur) {
        return changer(chauffeurId, plaque, utilisateur, ChangementVehicule.Origine.APPLICATION);
    }

    /**
     * Affectation ou changement décidé par la gestion depuis le back-office (ADR 0030) : mêmes appels Yango, origine
     * {@code GESTION} dans l'historique, messages d'erreur et notification adressés à la gestion et au chauffeur.
     *
     * @param plaque plaque d'un véhicule du parc, espaces et tirets acceptés
     * @return le véhicule désormais lié
     */
    public Vehicule affecter(UUID chauffeurId, String plaque, String utilisateur) {
        return changer(chauffeurId, plaque, utilisateur, ChangementVehicule.Origine.GESTION);
    }

    private Vehicule changer(UUID chauffeurId, String plaque, String utilisateur, ChangementVehicule.Origine origine) {
        boolean gestion = origine == ChangementVehicule.Origine.GESTION;
        if (Immatriculations.normaliser(plaque) == null) {
            throw new ExceptionMetier("PLAQUE_INVALIDE", "Saisissez la plaque d'immatriculation du véhicule.");
        }
        if (Immatriculations.valide(plaque) == null) {
            throw new ExceptionMetier("PLAQUE_INVALIDE", Immatriculations.MESSAGE_FORMATS);
        }
        FicheChauffeur fiche = transaction.executer(() -> chauffeurs.findById(chauffeurId))
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", chauffeurId));
        String yangoDriverId = fiche.yangoDriverId();
        if (yangoDriverId == null) {
            throw new ExceptionMetier("PROFIL_YANGO_ABSENT", gestion
                    ? "Le profil Yango de ce chauffeur n'est pas encore créé." : "Votre profil Yango n'est pas encore créé.");
        }
        Vehicule actuel = transaction.executer(() -> chauffeurs.vehiculeDe(chauffeurId)).orElse(null);

        // Plaque retrouvée quelle que soit sa ponctuation, dans la copie locale du parc puis chez Yango (ADR 0022).
        VehiculeParcYango demande = appelYango(gestion, () -> recherche.parPlaque(plaque))
                .orElseThrow(() -> new ExceptionMetier("VEHICULE_INCONNU",
                        "Aucun véhicule du parc ne porte cette plaque."));
        // Tout véhicule du parc peut être pris, quel que soit son statut chez Yango ; un véhicule peut être partagé
        // entre plusieurs chauffeurs (ADR 0016).
        if (actuel != null && actuel.yangoCarId().equals(demande.yangoCarId())) {
            throw gestion
                    ? new ExceptionMetier("DEJA_SON_VEHICULE", "Ce véhicule est déjà celui du chauffeur.")
                    : new ExceptionMetier("DEJA_VOTRE_VEHICULE", "Ce véhicule est déjà le vôtre.");
        }

        if (actuel != null) {
            appelYango(gestion, () -> {
                yango.detacherVehicule(yangoDriverId, actuel.yangoCarId());
                return null;
            });
        }
        try {
            appelYango(gestion, () -> {
                yango.lierVehicule(yangoDriverId, demande.yangoCarId());
                return null;
            });
        } catch (ExceptionMetier e) {
            remettre(yangoDriverId, actuel);
            throw e;
        }

        Vehicule nouveau = new Vehicule(demande.yangoCarId(), demande.immatriculation(), demande.marque(),
                demande.modele());
        transaction.executer(() -> {
            chauffeurs.enregistrerVehicule(chauffeurId, new ProfilChauffeurYango.VehiculeYango(
                    nouveau.yangoCarId(), nouveau.immatriculation(), nouveau.marque(), nouveau.modele()));
            chauffeurs.enregistrerChangementVehicule(chauffeurId, new ChangementVehicule(horloge.instant(), actuel,
                    nouveau, origine));
            audit.tracer(utilisateur, "CHANGEMENT_VEHICULE", "chauffeur:" + chauffeurId,
                    actuel == null ? Map.of() : Map.of("yangoCarId", actuel.yangoCarId(),
                            "immatriculation", String.valueOf(actuel.immatriculation())),
                    Map.of("yangoCarId", nouveau.yangoCarId(), "immatriculation", nouveau.immatriculation()));
            // Le chauffeur, puis ceux qui partageaient ce véhicule (à défaut la gestion s'il roulait) : ADR 0018.
            if (gestion) {
                alertes.vehiculeAffecte(fiche, nouveau);
            } else {
                alertes.vehiculeChange(fiche, actuel, nouveau);
            }
            alertes.vehiculePris(fiche, nouveau, demande.statut());
        });
        return nouveau;
    }

    /** Liaison refusée après le détachement : le chauffeur retrouve son ancien véhicule. */
    private void remettre(String yangoDriverId, Vehicule actuel) {
        if (actuel == null) {
            return;
        }
        try {
            yango.lierVehicule(yangoDriverId, actuel.yangoCarId());
        } catch (RuntimeException e) {
            LOG.error("Chauffeur Yango {} sans véhicule : remise de {} impossible ({})", yangoDriverId,
                    actuel.yangoCarId(), e.getMessage());
        }
    }

    private static <T> T appelYango(boolean gestion, Supplier<T> appel) {
        try {
            return appel.get();
        } catch (SaisieManuelleRequiseException e) {
            throw new ExceptionMetier("CHANGEMENT_VEHICULE_MANUEL", gestion
                    ? "Le changement de véhicule se fait pour le moment dans le Control room de Yango."
                    : "Le changement de véhicule se fait pour le moment auprès de votre gestionnaire.");
        } catch (YangoApiException e) {
            if (e.transitoire()) {
                throw new ExceptionMetier("YANGO_INDISPONIBLE",
                        "Yango ne répond pas pour le moment. Réessayez dans quelques minutes.");
            }
            LOG.warn("Changement de véhicule refusé par Yango : {}", e.getMessage());
            throw new ExceptionMetier("CHANGEMENT_VEHICULE_REFUSE", gestion
                    ? "Yango a refusé le changement de véhicule : " + e.getMessage()
                    : "Yango a refusé le changement de véhicule. Contactez votre gestionnaire.");
        }
    }
}
