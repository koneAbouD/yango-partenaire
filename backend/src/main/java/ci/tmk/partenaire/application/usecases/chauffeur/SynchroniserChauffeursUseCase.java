package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.BilanSynchronisation;
import ci.tmk.partenaire.application.domain.chauffeur.ChangementVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurExistant;
import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.PageProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.ParametresSynchronisation;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;
import ci.tmk.partenaire.application.domain.yango.RequeteProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.SyncEtat;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.event.EvenementPublisher;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.AccesNumeroService;
import ci.tmk.partenaire.application.services.AlertesCompteService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Synchronisation rejouable (upsert par {@code yango_driver_id}) des profils chauffeurs du parc : toutes les
 * 15 min en incrémental, complète chaque nuit. Un passage en {@code fired} publie {@link ChauffeurLicencie}.
 */
public class SynchroniserChauffeursUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(SynchroniserChauffeursUseCase.class);
    private static final String LICENCIE = "fired";

    private enum Resultat { CREE, MODIFIE, LICENCIE }

    private final YangoFleetClient yango;
    private final ChauffeurRepository chauffeurs;
    private final SyncEtatRepository syncEtat;
    private final ExecuteurTransactionnel transaction;
    private final EvenementPublisher evenements;
    private final ParametresSynchronisation conf;
    private final Clock horloge;
    private final AlertesCompteService alertes;
    private final AccesNumeroService acces;

    public SynchroniserChauffeursUseCase(YangoFleetClient yango, ChauffeurRepository chauffeurs,
                                         SyncEtatRepository syncEtat, ExecuteurTransactionnel transaction,
                                         EvenementPublisher evenements, ParametresSynchronisation conf, Clock horloge,
                                         AlertesCompteService alertes, AccesNumeroService acces) {
        this.yango = yango;
        this.chauffeurs = chauffeurs;
        this.syncEtat = syncEtat;
        this.transaction = transaction;
        this.evenements = evenements;
        this.conf = conf;
        this.horloge = horloge;
        this.alertes = alertes;
        this.acces = acces;
    }

    /**
     * @param complete {@code true} : tout le parc ; {@code false} : profils modifiés depuis la dernière fenêtre,
     *                 avec un chevauchement de sécurité
     */
    public BilanSynchronisation executer(boolean complete) {
        Instant fin = horloge.instant();
        SyncEtat etat = syncEtat.findByFlux(FluxSync.CHAUFFEURS).orElse(SyncEtat.vierge(FluxSync.CHAUFFEURS));
        Instant debut = complete || etat.fenetreFin() == null ? null : etat.fenetreFin().minus(conf.chevauchement());
        OffsetDateTime majDepuis = debut == null ? null : debut.atOffset(ZoneOffset.UTC);

        int lus = 0;
        int crees = 0;
        int modifies = 0;
        int licencies = 0;
        try {
            int offset = 0;
            while (true) {
                PageProfilsChauffeurs page = yango.listerProfilsChauffeurs(
                        new RequeteProfilsChauffeurs(majDepuis, conf.taillePageProfils(), offset));
                for (ProfilChauffeurYango profil : page.profils()) {
                    Resultat resultat = transaction.executer(() -> enregistrer(profil));
                    lus++;
                    if (resultat == Resultat.CREE) {
                        crees++;
                    } else {
                        modifies++;
                    }
                    if (resultat == Resultat.LICENCIE) {
                        licencies++;
                    }
                }
                offset += page.profils().size();
                if (page.profils().size() < conf.taillePageProfils() || offset >= page.total()) {
                    break;
                }
            }
        } catch (YangoApiException e) {
            syncEtat.enregistrerErreur(FluxSync.CHAUFFEURS, e.getMessage(), horloge.instant());
            LOG.warn("Synchronisation des chauffeurs interrompue après {} profils : {}", lus, e.getMessage());
            throw e;
        }
        syncEtat.enregistrerSucces(FluxSync.CHAUFFEURS, debut, fin, null, horloge.instant());
        BilanSynchronisation bilan = new BilanSynchronisation(lus, crees, modifies, licencies);
        LOG.info("Synchronisation des chauffeurs ({}) : {}", complete ? "complète" : "incrémentale", bilan);
        return bilan;
    }

    /**
     * Importe à la demande le profil Yango portant ce numéro (connexion d'un chauffeur absent de la dernière
     * synchronisation). La recherche texte de la Fleet API est large : seuls les profils dont un numéro
     * correspond exactement sont enregistrés.
     *
     * @param telephone numéro normalisé {@code +225XXXXXXXXXX}
     * @return {@code true} si au moins un profil a été enregistré
     */
    public boolean importerParTelephone(String telephone) {
        PageProfilsChauffeurs page = yango.listerProfilsChauffeurs(
                new RequeteProfilsChauffeurs(null, conf.taillePageProfils(), 0, telephone));
        boolean trouve = false;
        for (ProfilChauffeurYango profil : page.profils()) {
            boolean correspond = profil.telephones().stream()
                    .anyMatch(t -> telephone.equals(Telephones.normaliserIvoirien(t)));
            if (correspond) {
                transaction.executer(() -> enregistrer(profil));
                trouve = true;
            }
        }
        LOG.info("Import Yango à la connexion ({}) : {}", Telephones.masquer(telephone),
                trouve ? "profil enregistré" : "aucun profil");
        return trouve;
    }

    private Resultat enregistrer(ProfilChauffeurYango profil) {
        Optional<ChauffeurExistant> existant = chauffeurs.verrouillerParYangoDriverId(profil.yangoDriverId());
        String telephone = profil.telephones().isEmpty() ? null : Telephones.normaliser(profil.telephones().getFirst());
        Instant maintenant = horloge.instant();
        UUID id;
        boolean changementStatut;
        if (existant.isEmpty()) {
            id = chauffeurs.creerDepuisYango(profil, telephone, maintenant);
            changementStatut = true;
        } else {
            id = existant.get().id();
            changementStatut = !Objects.equals(existant.get().workStatus(), profil.workStatus());
            chauffeurs.mettreAJourDepuisYango(id, profil, telephone, maintenant);
            if (!Objects.equals(existant.get().telephone(), telephone)) {
                // Numéro changé dans le Control room : aucun accès d'avant ne survit (ADR 0037).
                acces.changer(existant.get().telephone(), telephone, "yango");
            }
        }
        // Véhicule changé chez Yango (Control room) : il entre dans l'historique du chauffeur. Le premier véhicule
        // d'un chauffeur importé n'est pas un changement ; un changement fait depuis l'application est déjà en base.
        Vehicule avant = existant.isEmpty() ? null : chauffeurs.vehiculeDe(id).orElse(null);
        chauffeurs.enregistrerVehicule(id, profil.vehicule());
        ProfilChauffeurYango.VehiculeYango apres = profil.vehicule();
        if (avant != null && (apres == null || !avant.yangoCarId().equals(apres.yangoCarId()))) {
            Vehicule nouveau = apres == null ? null
                    : new Vehicule(apres.yangoCarId(), apres.immatriculation(), apres.marque(), apres.modele());
            chauffeurs.enregistrerChangementVehicule(id,
                    new ChangementVehicule(maintenant, avant, nouveau, ChangementVehicule.Origine.YANGO));
            // Le chauffeur est prévenu : un changement qu'il n'a pas demandé doit pouvoir être signalé vite.
            chauffeurs.findById(id).ifPresent(fiche -> alertes.vehiculeChange(fiche, avant, nouveau));
        }

        if (changementStatut && LICENCIE.equals(profil.workStatus())) {
            evenements.publier(new ChauffeurLicencie(id, profil.yangoDriverId()));
            return Resultat.LICENCIE;
        }
        return existant.isEmpty() ? Resultat.CREE : Resultat.MODIFIE;
    }
}
