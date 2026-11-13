package ci.tmk.partenaire.application.ports.auth;

import java.util.Collection;
import java.util.Optional;

/** API d'administration de Keycloak (compte de service partenaire-admin). */
public interface KeycloakAdminPort {

    Optional<String> idParNomUtilisateur(String nomUtilisateur);

    /**
     * Compte prêt à l'emploi (activé, courriel synthétique vérifié, sans action requise), comme le
     * provisionnement de VTC Manager.
     */
    String creerCompteMobile(String nomUtilisateur, String prenom, String nom);

    /** Ajoute les rôles manquants du client Partenaire (aucun n'est retiré, les rôles VTC ne sont pas touchés). */
    void attribuerRoles(String keycloakUserId, Collection<String> roles);

    /** Définit un mot de passe permanent ; refusé si la politique du realm n'est pas respectée. */
    void definirMotDePasse(String keycloakUserId, String motDePasse);

    /** Courriel Keycloak de réinitialisation du mot de passe ; sans effet si l'adresse est inconnue. */
    void envoyerReinitialisation(String email);
}
