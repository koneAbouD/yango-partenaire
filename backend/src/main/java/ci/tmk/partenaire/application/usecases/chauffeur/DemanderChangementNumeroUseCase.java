package ci.tmk.partenaire.application.usecases.chauffeur;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.JetonSuivi;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Origine;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Statut;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.ParametresChangementNumero;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.TropDeTentativesException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChangementNumeroRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import ci.tmk.partenaire.application.ports.persistence.TentativeConnexionRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.AlertesCompteService;
import ci.tmk.partenaire.application.services.IdentiteService;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.NumeroLibreService;

/**
 * Demande de changement de numéro (ADR 0037), par le chauffeur dans l'application ou par la gestion pour un chauffeur
 * qui n'y a plus accès. Rien ne change avant l'acceptation par la gestion ({@link TraiterChangementNumeroUseCase}).
 * <p>
 * Le chauffeur présente le jeton de sa session d'appareil, que l'application ne sort du coffre chiffré qu'avec son
 * code d'accès (ADR 0029) : un jeton d'accès seul ne suffit pas.
 */
public class DemanderChangementNumeroUseCase {

    private final ChangementNumeroRepository changements;
    private final ChauffeurRepository chauffeurs;
    private final ProspecteurRepository prospecteurs;
    private final SessionAppareilRepository sessions;
    private final NumeroLibreService numeros;
    private final TentativeConnexionRepository tentatives;
    private final NotificationService notifications;
    private final AlertesCompteService alertes;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final ParametresChangementNumero conf;
    private final Duration fenetreTentatives;
    private final Clock horloge;

    public DemanderChangementNumeroUseCase(ChangementNumeroRepository changements, ChauffeurRepository chauffeurs,
                                           ProspecteurRepository prospecteurs,
                                           SessionAppareilRepository sessions, NumeroLibreService numeros,
                                           TentativeConnexionRepository tentatives, Duration fenetreTentatives,
                                           NotificationService notifications, AlertesCompteService alertes,
                                           AuditRepository audit, ExecuteurTransactionnel transaction,
                                           ParametresChangementNumero conf, Clock horloge) {
        this.changements = changements;
        this.chauffeurs = chauffeurs;
        this.prospecteurs = prospecteurs;
        this.sessions = sessions;
        this.numeros = numeros;
        this.tentatives = tentatives;
        this.fenetreTentatives = fenetreTentatives;
        this.notifications = notifications;
        this.alertes = alertes;
        this.audit = audit;
        this.transaction = transaction;
        this.conf = conf;
        this.horloge = horloge;
    }

    public DemandeChangementNumero parChauffeur(UUID chauffeurId, String nouveauTelephone, String jetonAppareil,
                                                String appareilId, String par) {
        String nouveau = IdentiteService.telephoneValide(nouveauTelephone);
        // Compté à part : un essai refusé compte aussi.
        transaction.executer(() -> plafonner(chauffeur(chauffeurId).telephone()));
        return transaction.executer(() -> {
            FicheChauffeur c = chauffeur(chauffeurId);
            verifierSession(c, jetonAppareil, appareilId);
            if (prospecteurs.findByTelephone(c.telephone()).filter(p -> "ACTIF".equals(p.statut())).isPresent()) {
                throw new ExceptionMetier("NUMERO_PARTAGE", "Votre numéro sert aussi à votre compte de prospecteur : "
                        + "demandez le changement à votre gestionnaire.");
            }
            Instant possible = changements.dernierChangement(chauffeurId)
                    .map(le -> le.plus(conf.entreChangements())).orElse(null);
            if (possible != null && horloge.instant().isBefore(possible)) {
                throw new ExceptionMetier("CHANGEMENT_RECENT", "Votre numéro a déjà été changé il y a moins de "
                        + conf.entreChangements().toDays() + " jours. Voyez votre gestionnaire.");
            }
            if (changements.compterDuChauffeur(chauffeurId, horloge.instant().minus(Duration.ofDays(1)))
                    >= conf.demandesParJour()) {
                throw new ExceptionMetier("TROP_DE_DEMANDES",
                        "Trop de demandes aujourd'hui. Réessayez demain ou voyez votre gestionnaire.");
            }
            return creer(c, nouveau, Origine.APPLICATION, appareilId, par);
        });
    }

    /** Chauffeur sans accès à l'application, ou aussi prospecteur : aucun téléphone ne reste autorisé. */
    public DemandeChangementNumero parGestion(UUID chauffeurId, String nouveauTelephone, String par) {
        String nouveau = IdentiteService.telephoneValide(nouveauTelephone);
        return transaction.executer(() -> creer(chauffeur(chauffeurId), nouveau, Origine.GESTION, null, par));
    }

    public Optional<DemandeChangementNumero> derniere(UUID chauffeurId) {
        return transaction.executer(() -> changements.derniere(chauffeurId));
    }

    /** Le chauffeur renonce, ou bloque une demande qui n'est pas de lui, tant que rien n'est accepté. */
    public void annuler(UUID chauffeurId, String par) {
        Instant maintenant = horloge.instant();
        transaction.executer(() -> {
            DemandeChangementNumero d = changements.derniere(chauffeurId)
                    .flatMap(x -> changements.parIdVerrouille(x.id()))
                    .filter(x -> x.enAttente(maintenant))
                    .orElseThrow(() -> new ExceptionMetier("DEMANDE_CLOSE",
                            "Cette demande n'est plus en attente : elle ne peut plus être annulée."));
            changements.changerStatut(d.id(), Statut.ANNULEE, maintenant, par, null);
            audit.tracer(par, "NUMERO_ANNULE", "changement_numero:" + d.id(), null, trace(d));
        });
    }

    private DemandeChangementNumero creer(FicheChauffeur c, String nouveau, Origine origine, String appareilId,
                                          String par) {
        Instant maintenant = horloge.instant();
        numeros.verifierChauffeur(c);
        if (nouveau.equals(c.telephone())) {
            throw new ExceptionMetier("NUMERO_IDENTIQUE", "C'est déjà le numéro de ce compte.");
        }
        changements.expirer(maintenant);
        if (changements.derniere(c.id()).filter(d -> d.statut() == Statut.EN_ATTENTE || d.statut() == Statut.EN_COURS)
                .isPresent()) {
            throw new ExceptionMetier("DEMANDE_EN_COURS", "Un changement de numéro est déjà en attente.");
        }
        numeros.verifierNumero(c.id(), nouveau);
        if (changements.nouveauNumeroReserve(nouveau)) {
            throw NumeroLibreService.dejaUtilise();
        }
        DemandeChangementNumero d = new DemandeChangementNumero(UUID.randomUUID(), c.id(), c.telephone(), nouveau,
                origine, appareilId, par, Statut.EN_ATTENTE, maintenant, maintenant.plus(conf.validite()), 0, null,
                null, null);
        changements.inserer(d);
        String reference = d.id().toString();
        alertes.numeroDemande(c, reference);
        // Créée par la gestion aussi : une autre personne doit la vérifier.
        notifications.alerter("NUMERO_A_VALIDER", Map.of("nom", c.nomComplet()), reference, Roles.GESTIONNAIRE,
                Roles.ADMIN);
        audit.tracer(par, "NUMERO_DEMANDE", "changement_numero:" + d.id(), null, trace(d));
        return d;
    }

    private void plafonner(String telephone) {
        // Clé distincte de celle des connexions : une demande ne doit pas fermer l'accès au compte.
        String cle = "numero:" + telephone;
        Instant maintenant = horloge.instant();
        if (tentatives.compterParTelephone(cle, maintenant.minus(fenetreTentatives)) >= conf.tentativesMax()) {
            throw new TropDeTentativesException("Trop de tentatives. Réessayez dans "
                    + fenetreTentatives.toMinutes() + " minutes.");
        }
        tentatives.enregistrer(cle, null, maintenant);
    }

    private void verifierSession(FicheChauffeur c, String jetonAppareil, String appareilId) {
        boolean valable = sessions.parEmpreinteVerrouillee(JetonSuivi.empreinte(jetonAppareil))
                .filter(p -> p.jeton() != SessionAppareil.Jeton.RETIRE)
                .map(SessionAppareil.Presentation::session)
                .filter(s -> s.active(horloge.instant()) && s.appareilId().equals(appareilId)
                        && s.telephone().equals(c.telephone()))
                .isPresent();
        if (!valable) {
            throw new ExceptionMetier("SESSION_A_ROUVRIR",
                    "Votre session doit être rouverte. Déconnectez-vous, reconnectez-vous, puis réessayez.");
        }
    }

    private FicheChauffeur chauffeur(UUID id) {
        return chauffeurs.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", id));
    }

    static Map<String, Object> trace(DemandeChangementNumero d) {
        return Map.of("chauffeur", d.chauffeurId().toString(), "origine", d.origine().name(),
                "ancien", Telephones.masquer(d.ancienTelephone()), "nouveau", Telephones.masquer(d.nouveauTelephone()));
    }
}
