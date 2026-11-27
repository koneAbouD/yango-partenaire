package ci.tmk.partenaire.application.services;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.ports.auth.KeycloakAdminPort;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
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

    public OuvertureSessionMobileService(CompteMobileRepository comptes, KeycloakAdminPort admin,
                                         KeycloakAuthPort keycloak, ExecuteurTransactionnel transaction) {
        this.comptes = comptes;
        this.admin = admin;
        this.keycloak = keycloak;
        this.transaction = transaction;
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
