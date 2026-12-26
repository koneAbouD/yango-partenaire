package ci.tmk.partenaire.application.services;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.JetonSuivi;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.auth.ParametresConnexion;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.ports.auth.KeycloakAdminPort;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Émet les jetons d'un compte mobile autorisé (chauffeur, prospecteur). Le realm est celui de VTC Manager : un
 * chauffeur qui y a déjà un compte le garde ; sinon le compte est créé à la première connexion (nom
 * d'utilisateur au format VTC, {@code 2250701020304}). Les rôles CHAUFFEUR et/ou PROSPECTEUR sont ceux du client
 * Partenaire.
 * <p>
 * Les jetons viennent d'un échange de jetons (impersonation) : le mot de passe éventuel du compte n'est jamais
 * touché. Appelé hors transaction (Keycloak) ; seul le lien vers Keycloak est enregistré en base.
 */
public class OuvertureSessionMobileService {

    private static final Logger LOG = LoggerFactory.getLogger(OuvertureSessionMobileService.class);

    private final CompteMobileRepository comptes;
    private final KeycloakAdminPort admin;
    private final KeycloakAuthPort keycloak;
    private final ExecuteurTransactionnel transaction;
    private final SessionAppareilRepository sessions;
    private final ValidationConnexionRepository validations;
    private final ParametresConnexion conf;
    private final Clock horloge;

    public OuvertureSessionMobileService(CompteMobileRepository comptes, KeycloakAdminPort admin,
                                         KeycloakAuthPort keycloak, ExecuteurTransactionnel transaction,
                                         SessionAppareilRepository sessions, ValidationConnexionRepository validations,
                                         ParametresConnexion conf, Clock horloge) {
        this.comptes = comptes;
        this.admin = admin;
        this.keycloak = keycloak;
        this.transaction = transaction;
        this.sessions = sessions;
        this.validations = validations;
        this.conf = conf;
        this.horloge = horloge;
    }

    /**
     * Connexion par numéro sur un téléphone validé : jetons Keycloak, plus une session d'appareil (ADR 0029) qui
     * remplace celles déjà ouvertes pour ce numéro (un seul téléphone actif par compte). Les
     * autres téléphones ne sont plus autorisés et leurs jetons sont refusés aussitôt (ADR 0042).
     */
    public Jetons ouvrirSurAppareil(CompteMobile compte, String appareilId, String appareil) {
        Jetons jetons = ouvrir(compte);
        String jeton = JetonSuivi.nouveau();
        Instant maintenant = horloge.instant();
        transaction.executer(() -> {
            int fermees = sessions.revoquerOuvertes(compte.telephone(), maintenant,
                    SessionAppareil.MotifRevocation.NOUVELLE_CONNEXION, null);
            sessions.inserer(new SessionAppareil(UUID.randomUUID(), compte.telephone(), appareilId,
                    appareil == null || appareil.isBlank() ? null : appareil.trim(), maintenant, maintenant,
                    maintenant.plus(conf.dureeSessionAppareil()), null, null, null), JetonSuivi.empreinte(jeton));
            Instant emisLe = keycloak.contenu(jetons.jetonAcces()).emisLe();
            if (validations.garderSeulAppareil(compte.telephone(), appareilId) > 0) {
                sessions.remplacerTelephone(compte.telephone(), emisLe == null ? maintenant : emisLe);
            }
            if (fermees > 0) {
                LOG.info("Session d'appareil de {} remplacée ({} fermée(s))", Telephones.masquer(compte.telephone()),
                        fermees);
            }
        });
        return jetons.avecJetonAppareil(jeton);
    }

    public Jetons ouvrir(CompteMobile compte) {
        String keycloakUserId = compte.keycloakUserId();
        if (keycloakUserId == null) {
            // Compte partagé avec VTC Manager s'il existe déjà (même realm, même nom d'utilisateur).
            String nomUtilisateur = Telephones.identifiantKeycloak(compte.telephone());
            keycloakUserId = admin.idParNomUtilisateur(nomUtilisateur)
                    .orElseGet(() -> admin.creerCompteMobile(nomUtilisateur, compte.prenom(), compte.nom()));
            String id = keycloakUserId;
            transaction.executer(() -> comptes.lierKeycloak(compte.telephone(), id));
        }
        // Compte créé autrefois avec un prénom par défaut (« Chauffeur » pour un prospecteur) : on pose le vrai nom.
        // Simple confort d'affichage : un échec ne bloque pas la connexion.
        try {
            admin.corrigerNomParDefaut(keycloakUserId, compte.prenom(), compte.nom());
        } catch (RuntimeException e) {
            LOG.warn("Nom du compte Keycloak {} non corrigé : {}", keycloakUserId, e.getMessage());
        }
        // Les rôles suivent la situation du moment (un chauffeur peut devenir prospecteur).
        admin.attribuerRoles(keycloakUserId, compte.roles());
        return keycloak.emettrePour(keycloakUserId);
    }
}
