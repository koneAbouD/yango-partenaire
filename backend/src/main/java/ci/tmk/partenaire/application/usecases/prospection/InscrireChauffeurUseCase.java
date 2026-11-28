package ci.tmk.partenaire.application.usecases.prospection;

import java.time.Clock;
import java.time.Duration;
import java.time.Year;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.prospection.IdentiteChiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.NouvelleInscription;
import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.services.IdentiteService;
import ci.tmk.partenaire.application.services.NotificationService;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inscription d'un chauffeur par un prospecteur (section 6.2, étapes 1 et 2) : contrôle de doublon par
 * empreintes et contre le parc, signaux anti-fraude (section 6.6), puis mise en file de validation.
 * Idempotent : un dossier renvoyé après une coupure (même identifiant) n'est pas dupliqué.
 */
public class InscrireChauffeurUseCase {

    private final ProspecteurRepository prospecteurs;
    private final InscriptionRepository inscriptions;
    private final ChauffeurRepository chauffeurs;
    private final IdentiteService identites;
    private final NotificationService notifications;
    private final ParametresProspection conf;
    private final Clock horloge;

    public InscrireChauffeurUseCase(ProspecteurRepository prospecteurs, InscriptionRepository inscriptions,
                                    ChauffeurRepository chauffeurs, IdentiteService identites,
                                    NotificationService notifications, ParametresProspection conf, Clock horloge) {
        this.prospecteurs = prospecteurs;
        this.inscriptions = inscriptions;
        this.chauffeurs = chauffeurs;
        this.identites = identites;
        this.notifications = notifications;
        this.conf = conf;
        this.horloge = horloge;
    }

    @Transactional
    public InscriptionProspect executer(UUID prospecteurId, NouvelleInscription dossier) {
        Optional<InscriptionProspect> existante = inscriptions.findById(dossier.id());
        if (existante.isPresent()) {
            if (!prospecteurId.equals(existante.get().prospecteurId())) {
                throw new ExceptionMetier("INSCRIPTION_EXISTANTE", "Identifiant de dossier déjà utilisé");
            }
            return existante.get();
        }
        Prospecteur prospecteur = prospecteurs.findById(prospecteurId)
                .orElseThrow(() -> new RessourceIntrouvableException("Prospecteur", prospecteurId));
        if (!prospecteur.actif()) {
            throw new ExceptionMetier("PROSPECTEUR_SUSPENDU", "Votre compte prospecteur est suspendu");
        }
        controlerSaisie(dossier);
        if (dossier.vehicule() != null) {
            VehiculeACreer v = dossier.vehicule();
            dossier = dossier.avecVehicule(VehiculeACreer.saisi(v.marque(), v.modele(), v.annee(), v.couleur(),
                    v.immatriculation(), v.boite(), Year.now(horloge.withZone(Horaires.FUSEAU_METIER))));
        }

        String telephone = IdentiteService.telephoneValide(dossier.telephone());
        IdentiteChiffree identite = identites.proteger(telephone, dossier.numeroPermis(), dossier.numeroPiece());
        if (inscriptions.dossierVivantAvecEmpreinte(identite.empreinteTelephone(), identite.empreintePermis(),
                identite.empreintePiece()).isPresent()) {
            throw new ExceptionMetier("DOUBLON_INSCRIPTION",
                    "Ce chauffeur (téléphone ou permis) a déjà un dossier en cours");
        }
        if (chauffeurs.findByTelephoneOuPermis(telephone, IdentiteService.normaliserNumero(dossier.numeroPermis()))
                .isPresent()) {
            throw new ExceptionMetier("DOUBLON_PARC", "Ce chauffeur fait déjà partie du parc");
        }

        List<String> signaux = signauxFraude(prospecteurId, dossier);
        inscriptions.inserer(prospecteurId, dossier, identite, signaux);

        String suffixe = signaux.isEmpty() ? "" : " Signaux : " + String.join(", ", signaux) + ".";
        // Création sans validation (ADR 0025) : le dossier sans signal sera validé d'office à la photo du permis.
        if (!(prospecteur.creationDirecte() && signaux.isEmpty())) {
            notifications.alerter("INSCRIPTION_A_VALIDER", Map.of("prospecteur", prospecteur.nom(),
                    "chauffeur", dossier.prenom() + " " + dossier.nom(), "signaux", suffixe),
                    dossier.id().toString(), Roles.GESTIONNAIRE, Roles.SUPERVISEUR);
        }
        if (!signaux.isEmpty()) {
            notifications.alerter("INSCRIPTION_SUSPECTE", Map.of("prospecteur", prospecteur.nom(),
                    "motif", String.join(", ", signaux)), dossier.id().toString(), Roles.SUPERVISEUR, Roles.ADMIN);
        }
        return inscriptions.findById(dossier.id()).orElseThrow();
    }

    /**
     * Dossier saisi par la gestion depuis le back-office (ADR 0023) : sans prospecteur (aucune commission), sans
     * signaux anti-fraude ni alerte de file ; la validation suit aussitôt ({@code AjouterChauffeurUseCase}).
     */
    @Transactional
    public InscriptionProspect enregistrerParGestion(String par, NouvelleInscription dossier) {
        Optional<InscriptionProspect> existante = inscriptions.findById(dossier.id());
        if (existante.isPresent()) {
            return existante.get();
        }
        controlerSaisie(dossier);
        if (dossier.vehicule() != null) {
            VehiculeACreer v = dossier.vehicule();
            dossier = dossier.avecVehicule(VehiculeACreer.saisi(v.marque(), v.modele(), v.annee(), v.couleur(),
                    v.immatriculation(), v.boite(), Year.now(horloge.withZone(Horaires.FUSEAU_METIER))));
        }
        String telephone = IdentiteService.telephoneValide(dossier.telephone());
        IdentiteChiffree identite = identites.proteger(telephone, dossier.numeroPermis(), dossier.numeroPiece());
        if (inscriptions.dossierVivantAvecEmpreinte(identite.empreinteTelephone(), identite.empreintePermis(),
                identite.empreintePiece()).isPresent()) {
            throw new ExceptionMetier("DOUBLON_INSCRIPTION",
                    "Ce chauffeur (téléphone ou permis) a déjà un dossier en cours");
        }
        if (chauffeurs.findByTelephoneOuPermis(telephone, IdentiteService.normaliserNumero(dossier.numeroPermis()))
                .isPresent()) {
            throw new ExceptionMetier("DOUBLON_PARC", "Ce chauffeur fait déjà partie du parc");
        }
        inscriptions.inserer(null, par, dossier, identite, List.of());
        return inscriptions.findById(dossier.id()).orElseThrow();
    }

    private void controlerSaisie(NouvelleInscription d) {
        if (d.id() == null || d.prenom() == null || d.prenom().isBlank() || d.nom() == null || d.nom().isBlank()
                || d.permisDelivreLe() == null || d.permisExpireLe() == null || d.saisieLe() == null) {
            throw new ExceptionMetier("DOSSIER_INCOMPLET", "Prénom, nom, dates du permis et date de saisie sont obligatoires");
        }
        LocalDate aujourdhui = LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER));
        if (!d.permisExpireLe().isAfter(aujourdhui)) {
            throw new ExceptionMetier("PERMIS_EXPIRE", "Le permis de conduire est expiré");
        }
        if (d.saisieLe().isAfter(horloge.instant().plus(Duration.ofMinutes(10)))) {
            throw new ExceptionMetier("DATE_SAISIE_INVALIDE", "La date de saisie est dans le futur");
        }
    }

    /** Inscriptions en rafale, appareil partagé entre prospecteurs, dossiers multiples au même endroit. */
    private List<String> signauxFraude(UUID prospecteurId, NouvelleInscription d) {
        List<String> signaux = new ArrayList<>();
        Instant maintenant = horloge.instant();
        if (inscriptions.compterDepuis(prospecteurId, maintenant.minus(Duration.ofHours(1))) >= conf.rafaleParHeure()) {
            signaux.add("RAFALE");
        }
        if (d.appareilId() != null && inscriptions.appareilUtiliseParUnAutre(d.appareilId(), prospecteurId)) {
            signaux.add("APPAREIL_PARTAGE");
        }
        if (d.latitude() != null && d.longitude() != null && inscriptions.compterProches(d.latitude(), d.longitude(),
                conf.ecartPositionDegres(), maintenant.minus(Duration.ofDays(7))) >= conf.dossiersMemePosition()) {
            signaux.add("MEME_POSITION");
        }
        return signaux;
    }
}
