package ci.tmk.partenaire.application.usecases.prospection;

import java.util.Objects;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.ProfilChauffeurApporte;
import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.domain.prospection.ResultatAjoutVehicule;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.DemandeVehiculeRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.usecases.chauffeur.ChangerVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.DemandesVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.GererVehiculesParcUseCase;

/**
 * Le prospecteur suit les chauffeurs qu'il a inscrits et gère leur véhicule (ADR 0024) : affecter un véhicule du
 * parc par sa plaque, ou en ajouter un nouveau au parc pour le chauffeur. Seulement ses propres dossiers (un autre
 * dossier est introuvable pour lui), et une fois le profil créé chez Yango.
 */
public class ChauffeursDuProspecteurUseCase {

    private final InscriptionRepository inscriptions;
    private final ChauffeurRepository chauffeurs;
    private final ChangerVehiculeUseCase changement;
    private final GererVehiculesParcUseCase parc;
    private final ExecuteurTransactionnel transaction;
    private final ProspecteurRepository prospecteurs;
    private final DemandeVehiculeRepository demandes;
    private final DemandesVehiculeUseCase demandesVehicule;

    public ChauffeursDuProspecteurUseCase(InscriptionRepository inscriptions, ChauffeurRepository chauffeurs,
                                          ChangerVehiculeUseCase changement, GererVehiculesParcUseCase parc,
                                          ExecuteurTransactionnel transaction, ProspecteurRepository prospecteurs,
                                          DemandeVehiculeRepository demandes, DemandesVehiculeUseCase demandesVehicule) {
        this.inscriptions = inscriptions;
        this.chauffeurs = chauffeurs;
        this.changement = changement;
        this.parc = parc;
        this.transaction = transaction;
        this.prospecteurs = prospecteurs;
        this.demandes = demandes;
        this.demandesVehicule = demandesVehicule;
    }

    public ProfilChauffeurApporte profil(UUID prospecteurId, UUID inscriptionId) {
        return transaction.executer(() -> {
            InscriptionProspect i = dossier(prospecteurId, inscriptionId);
            FicheChauffeur fiche = i.chauffeurId() == null ? null : chauffeurs.findById(i.chauffeurId()).orElse(null);
            Vehicule vehicule = fiche == null ? null : chauffeurs.vehiculeDe(fiche.id()).orElse(null);
            return new ProfilChauffeurApporte(i, fiche, vehicule, demandes.derniere(inscriptionId).orElse(null));
        });
    }

    /** Affecte au chauffeur un véhicule déjà dans le parc, retrouvé par sa plaque (ponctuation indifférente). */
    public Vehicule affecterVehicule(UUID prospecteurId, UUID inscriptionId, String plaque, String par) {
        return changement.executer(chauffeurCree(prospecteurId, inscriptionId), plaque, par);
    }

    /**
     * Nouveau véhicule pour le chauffeur : créé chez Yango et lié si le prospecteur est autorisé à créer sans
     * validation, sinon demandé à la gestion (ADR 0025). Les affectations, elles, restent directes.
     */
    public ResultatAjoutVehicule ajouterVehicule(UUID prospecteurId, UUID inscriptionId, VehiculeACreer vehicule,
                                                 String par) {
        UUID chauffeurId = chauffeurCree(prospecteurId, inscriptionId);
        Prospecteur prospecteur = transaction.executer(() -> prospecteurs.findById(prospecteurId))
                .orElseThrow(() -> new RessourceIntrouvableException("Prospecteur", prospecteurId));
        if (prospecteur.creationDirecte()) {
            return new ResultatAjoutVehicule(parc.ajouter(vehicule, chauffeurId, par), null);
        }
        InscriptionProspect i = profil(prospecteurId, inscriptionId).inscription();
        return new ResultatAjoutVehicule(null, demandesVehicule.demander(prospecteurId, prospecteur.nom(),
                inscriptionId, chauffeurId, i.nomComplet(), vehicule));
    }

    private UUID chauffeurCree(UUID prospecteurId, UUID inscriptionId) {
        ProfilChauffeurApporte p = profil(prospecteurId, inscriptionId);
        if (!p.profilCree()) {
            throw new ExceptionMetier("PROFIL_NON_CREE",
                    "Le profil Yango de ce chauffeur n'est pas encore créé : réessayez après sa validation.");
        }
        return p.fiche().id();
    }

    private InscriptionProspect dossier(UUID prospecteurId, UUID inscriptionId) {
        return inscriptions.findById(inscriptionId)
                .filter(i -> Objects.equals(i.prospecteurId(), prospecteurId))
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", inscriptionId));
    }
}
