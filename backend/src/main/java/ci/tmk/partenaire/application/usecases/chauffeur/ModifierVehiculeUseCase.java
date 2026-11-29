package ci.tmk.partenaire.application.usecases.chauffeur;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.yango.DetailVehiculeYango;
import ci.tmk.partenaire.application.domain.yango.FicheVehicule;
import ci.tmk.partenaire.application.domain.yango.ModificationVehicule;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.RechercheVehiculeService;

/**
 * Modification d'un véhicule du parc depuis le back-office (ADR 0031) : Yango d'abord (lecture du véhicule, puis
 * {@code PUT} du corps complet où seuls les champs changés sont remplacés), puis la copie locale, les véhicules des
 * chauffeurs liés et l'audit. Appels directs, hors transaction : pas d'argent en jeu, le gestionnaire attend.
 */
public class ModifierVehiculeUseCase {

    private final YangoFleetClient yango;
    private final RechercheVehiculeService recherche;
    private final ChauffeurRepository chauffeurs;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final ConsulterVehiculeUseCase consultation;

    public ModifierVehiculeUseCase(YangoFleetClient yango, RechercheVehiculeService recherche,
                                   ChauffeurRepository chauffeurs, AuditRepository audit,
                                   ExecuteurTransactionnel transaction, ConsulterVehiculeUseCase consultation) {
        this.yango = yango;
        this.recherche = recherche;
        this.chauffeurs = chauffeurs;
        this.audit = audit;
        this.transaction = transaction;
        this.consultation = consultation;
    }

    /** @param saisie contrôlée par {@link ModificationVehicule#saisie} ; champs nuls inchangés */
    public FicheVehicule executer(String yangoCarId, ModificationVehicule saisie, String par) {
        DetailVehiculeYango actuel = appelYango(yangoCarId, () -> yango.lireVehicule(yangoCarId));
        ModificationVehicule changements = saisie.changementsPar(actuel);
        if (changements.vide()) {
            return consultation.enregistrer(actuel);
        }
        if (changements.immatriculation() != null) {
            appelYango(yangoCarId, () -> recherche.parPlaque(changements.immatriculation()))
                    .filter(autre -> !autre.yangoCarId().equals(yangoCarId))
                    .ifPresent(autre -> {
                        throw new ExceptionMetier("VEHICULE_EXISTANT",
                                "Un autre véhicule du parc porte déjà la plaque " + autre.immatriculation() + ".");
                    });
        }
        appelYango(yangoCarId, () -> {
            yango.modifierVehicule(yangoCarId, changements);
            return null;
        });
        // Yango fait foi (libellé de couleur compris) ; s'il ne se relit pas, la modification envoyée suffit.
        DetailVehiculeYango apres;
        try {
            apres = yango.lireVehicule(yangoCarId);
        } catch (RuntimeException e) {
            apres = actuel.apres(changements, changements.couleur() == null ? null : changements.couleur().name());
        }
        DetailVehiculeYango modifie = apres;
        FicheVehicule fiche = consultation.enregistrer(modifie);
        transaction.executer(() -> {
            chauffeurs.actualiserVehicule(new Vehicule(yangoCarId, modifie.immatriculation(), modifie.marque(),
                    modifie.modele()));
            audit.tracer(par, "VEHICULE_MODIFIE", "vehicule:" + yangoCarId, champs(changements, actuel),
                    champs(changements, modifie));
        });
        return fiche;
    }

    /** Valeurs de {@code v} pour les seuls champs modifiés. */
    private static Map<String, Object> champs(ModificationVehicule changements, DetailVehiculeYango v) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (changements.immatriculation() != null) {
            m.put("immatriculation", v.immatriculation());
        }
        if (changements.marque() != null) {
            m.put("marque", v.marque());
        }
        if (changements.modele() != null) {
            m.put("modele", v.modele());
        }
        if (changements.annee() != null) {
            m.put("annee", v.annee());
        }
        if (changements.couleur() != null) {
            m.put("couleur", v.couleur() == null ? v.couleurYango() : v.couleur().name());
        }
        if (changements.boite() != null) {
            m.put("boite", v.boite() == null ? null : v.boite().name());
        }
        if (changements.statut() != null) {
            m.put("statut", v.statut());
        }
        return m;
    }

    private static <T> T appelYango(String yangoCarId, Supplier<T> appel) {
        try {
            return appel.get();
        } catch (SaisieManuelleRequiseException e) {
            throw new ExceptionMetier("MODIFICATION_VEHICULE_MANUELLE",
                    "La modification de véhicule se fait pour le moment dans le Control room de Yango.");
        } catch (YangoApiException e) {
            if (e.statut() == 404) {
                throw new RessourceIntrouvableException("Véhicule", yangoCarId);
            }
            throw e.transitoire()
                    ? new ExceptionMetier("YANGO_INDISPONIBLE", "Yango ne répond pas. Réessayez dans quelques minutes.")
                    : new ExceptionMetier("MODIFICATION_VEHICULE_REFUSEE",
                            "Yango a refusé la modification du véhicule : " + e.getMessage());
        }
    }
}
