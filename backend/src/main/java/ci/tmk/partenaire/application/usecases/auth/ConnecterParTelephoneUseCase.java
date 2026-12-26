package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.DemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.JetonSuivi;
import ci.tmk.partenaire.application.domain.auth.MotifDemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.ParametresConnexion;
import ci.tmk.partenaire.application.domain.auth.ResultatConnexion;
import ci.tmk.partenaire.application.domain.auth.StatutDemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.Valideur;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.exception.TropDeTentativesException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.persistence.TentativeConnexionRepository;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.AlertesCompteService;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.OuvertureSessionMobileService;
import ci.tmk.partenaire.application.usecases.chauffeur.SynchroniserChauffeursUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Connexion d'un chauffeur ou d'un prospecteur par son numéro de téléphone (ADR 0015). Sur un téléphone déjà
 * validé pour ce numéro, la session s'ouvre ; sur un téléphone jamais vu, une demande part au prospecteur qui a
 * inscrit le chauffeur, au superviseur du prospecteur, sinon à la gestion (ADR 0017). Le numéro doit être celui d'un chauffeur actif du parc ou d'un prospecteur actif. Absent de la
 * base, il est cherché chez Yango ({@code driver-profiles/list}, recherche texte) et le chauffeur importé. Les
 * jetons émis servent aussitôt à choisir le code d'accès de l'appareil, qui protège les connexions suivantes.
 */
public class ConnecterParTelephoneUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ConnecterParTelephoneUseCase.class);

    private final CompteMobileRepository comptes;
    private final SynchroniserChauffeursUseCase synchronisation;
    private final OuvertureSessionMobileService ouverture;
    private final ExecuteurTransactionnel transaction;
    private final TentativeConnexionRepository tentatives;
    private final ParametresConnexion conf;
    private final ValidationConnexionRepository validations;
    private final NotificationService notifications;
    private final Clock horloge;
    private final AlertesCompteService alertes;

    public ConnecterParTelephoneUseCase(CompteMobileRepository comptes, SynchroniserChauffeursUseCase synchronisation,
                                        OuvertureSessionMobileService ouverture, ExecuteurTransactionnel transaction,
                                        TentativeConnexionRepository tentatives, ParametresConnexion conf,
                                        ValidationConnexionRepository validations, NotificationService notifications,
                                        Clock horloge, AlertesCompteService alertes) {
        this.comptes = comptes;
        this.synchronisation = synchronisation;
        this.ouverture = ouverture;
        this.transaction = transaction;
        this.tentatives = tentatives;
        this.conf = conf;
        this.validations = validations;
        this.notifications = notifications;
        this.horloge = horloge;
        this.alertes = alertes;
    }

    /**
     * @param ip         adresse du client (derrière Nginx, celle de X-Forwarded-For) ; {@code null} si inconnue
     * @param appareilId identifiant stable du téléphone, tiré au sort par l'application à sa première ouverture
     * @param appareil   libellé lisible (« Android », « iPhone »), montré au valideur
     * @param codeOublie code d'accès oublié ou bloqué : un administrateur valide, même sur un téléphone connu (ADR 0041)
     * @return la session si ce téléphone est déjà validé pour ce numéro, sinon une demande à faire valider
     */
    public ResultatConnexion executer(String telephoneSaisi, String ip, String appareilId, String appareil,
                                      boolean codeOublie) {
        String telephone = Telephones.normaliserIvoirien(telephoneSaisi);
        // Plafond vérifié avant tout appel à Yango ou à Keycloak : une rafale ne coûte ni quota ni compte.
        transaction.executer(() -> plafonner(telephone, ip));
        if (telephone == null) {
            throw new ExceptionMetier("TELEPHONE_INVALIDE", "Numéro attendu : 10 chiffres, par exemple 07 00 00 00 00");
        }
        if (appareilId == null || appareilId.isBlank()) {
            throw new ExceptionMetier("APPAREIL_INCONNU", "Mettez à jour l'application pour vous connecter.");
        }
        CompteMobile compte = eligible(telephone).or(() -> importer(telephone))
                .orElseThrow(() -> new AuthentificationRefuseeException("COMPTE_INCONNU",
                        "Aucun chauffeur ni prospecteur actif n'est associé à ce numéro."));
        if (!codeOublie && transaction.executer(() -> validations.appareilConnu(telephone, appareilId))) {
            ResultatConnexion.Ouverte ouverte = new ResultatConnexion.Ouverte(
                    ouverture.ouvrirSurAppareil(compte, appareilId, appareil));
            // Après l'ouverture seulement : une session refusée par Keycloak n'alerte personne (ADR 0018).
            transaction.executer(() -> alertes.nouvelleConnexion(telephone, appareil, "appareil:" + appareilId));
            return ouverte;
        }
        return demanderValidation(compte, appareilId, appareil, codeOublie);
    }

    /**
     * Téléphone jamais vu pour ce numéro : une demande part au valideur (ADR 0017). Code oublié : le téléphone n'est
     * plus autorisé et la demande part aux administrateurs, jamais au prospecteur (ADR 0041). Ancien
     * téléphone, remplacé depuis par un autre : le back-office décide, pas le prospecteur (ADR 0042). Le jeton de suivi n'est remis
     * qu'ici, au téléphone demandeur.
     */
    private ResultatConnexion.EnAttente demanderValidation(CompteMobile compte, String appareilId, String appareil,
                                                           boolean codeOublie) {
        Instant maintenant = horloge.instant();
        String jeton = JetonSuivi.nouveau();
        String role = compte.roles().contains(Roles.CHAUFFEUR) ? Roles.CHAUFFEUR : Roles.PROSPECTEUR;
        String nom = Stream.of(compte.prenom(), compte.nom())
                .filter(t -> t != null && !t.isBlank()).collect(Collectors.joining(" "));
        DemandeConnexion demande = transaction.executer(() -> {
            MotifDemandeConnexion motif = codeOublie ? MotifDemandeConnexion.CODE_OUBLIE
                    : validations.appareilDejaUtilise(compte.telephone(), appareilId)
                            ? MotifDemandeConnexion.ANCIEN_TELEPHONE : MotifDemandeConnexion.NOUVEAU_TELEPHONE;
            Valideur valideur = motif != MotifDemandeConnexion.NOUVEAU_TELEPHONE ? Valideur.GESTION
                    : validations.valideurProspecteur(compte.telephone()).orElse(Valideur.GESTION);
            if (codeOublie) {
                validations.oublierAppareil(compte.telephone(), appareilId);
            }
            validations.remplacerEnAttente(compte.telephone(), appareilId);
            DemandeConnexion d = new DemandeConnexion(UUID.randomUUID(), compte.telephone(), appareilId,
                    appareil == null || appareil.isBlank() ? null : appareil.trim(),
                    nom.isEmpty() ? Telephones.masquer(compte.telephone()) : nom, role, valideur,
                    JetonSuivi.empreinte(jeton), StatutDemandeConnexion.EN_ATTENTE, maintenant,
                    maintenant.plus(conf.dureeValidation()), null, null, motif);
            validations.inserer(d);
            if (codeOublie) {
                notifications.alerter("CODE_OUBLIE_A_VALIDER",
                        Map.of("nom", d.nomDemandeur(), "telephone", Telephones.masquer(d.telephone())),
                        d.id().toString(), Roles.ADMIN);
            } else if (valideur.type() == Valideur.Type.GESTION) {
                notifications.alerter(motif == MotifDemandeConnexion.ANCIEN_TELEPHONE ? "ANCIEN_TELEPHONE_A_VALIDER"
                                : "CONNEXION_A_VALIDER",
                        Map.of("nom", d.nomDemandeur(), "telephone", Telephones.masquer(d.telephone())),
                        d.id().toString(), Roles.GESTIONNAIRE, Roles.ADMIN);
            }
            return d;
        });
        LOG.info("Connexion de {} à valider ({}) : validation demandée à {}",
                Telephones.masquer(demande.telephone()), demande.motif(), demande.valideur().type());
        return new ResultatConnexion.EnAttente(demande.id(), jeton, demande.valideur(), demande.expireLe(), demande.motif());
    }

    /**
     * Refuse au-delà de {@link ParametresConnexion#tentativesParNumero()} tentatives pour un numéro, ou de
     * {@link ParametresConnexion#tentativesParIp()} depuis une adresse, sur la fenêtre glissante ; sinon la tentative
     * est comptée (réussie ou non). Les refus ne sont pas comptés : la fenêtre se vide d'elle-même.
     */
    private void plafonner(String telephone, String ip) {
        Instant maintenant = horloge.instant();
        Instant depuis = maintenant.minus(conf.fenetre());
        tentatives.purgerAvant(depuis);
        boolean ipSaturee = ip != null && tentatives.compterParIp(ip, depuis) >= conf.tentativesParIp();
        boolean numeroSature = telephone != null
                && tentatives.compterParTelephone(telephone, depuis) >= conf.tentativesParNumero();
        if (ipSaturee || numeroSature) {
            LOG.warn("Connexion par numéro refusée, plafond atteint ({}{})", Telephones.masquer(telephone),
                    ipSaturee ? ", adresse " + ip : "");
            throw new TropDeTentativesException("Trop de tentatives de connexion. Réessayez dans "
                    + conf.fenetre().toMinutes() + " minutes.");
        }
        tentatives.enregistrer(telephone, ip, maintenant);
    }

    /** Chauffeur actif et/ou prospecteur actif : les rôles du compte suivent ce qui est trouvé. */
    private Optional<CompteMobile> eligible(String telephone) {
        return transaction.executer(() -> comptes.eligible(telephone));
    }

    /** Appel Yango hors transaction ; l'import lui-même se fait dans ses propres transactions. */
    private Optional<CompteMobile> importer(String telephone) {
        try {
            return synchronisation.importerParTelephone(telephone) ? eligible(telephone) : Optional.empty();
        } catch (YangoApiException e) {
            LOG.warn("Vérification du numéro {} chez Yango impossible : {}", Telephones.masquer(telephone),
                    e.getMessage());
            throw new ServiceAuthentificationIndisponibleException(
                    "Vérification du numéro impossible pour le moment. Réessayez dans quelques minutes.", e);
        }
    }
}
