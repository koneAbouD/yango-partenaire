package ci.tmk.partenaire.application.ports.auth;

import java.util.Collection;
import java.util.Optional;

/** API d'administration de Keycloak (compte de service partenaire-admin). */
public interface KeycloakAdminPort {

    Optional<String> idParNomUtilisateur(String nomUtilisateur);

    /** Compte prêt à l'emploi (activé, sans action requise), nom d'utilisateur et attribut {@code telephone}. */
    String creerCompteMobile(String telephone, String prenom, String nom);

    /** Ajoute les rôles realm manquants (aucun n'est retiré). */
    void attribuerRoles(String keycloakUserId, Collection<String> roles);

    /** Définit un mot de passe permanent ; refusé si la politique du realm n'est pas respectée. */
    void definirMotDePasse(String keycloakUserId, String motDePasse);

    /** Courriel Keycloak de réinitialisation du mot de passe ; sans effet si l'adresse est inconnue. */
    void envoyerReinitialisation(String email);
}
