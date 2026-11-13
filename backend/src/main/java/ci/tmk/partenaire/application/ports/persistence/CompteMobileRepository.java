package ci.tmk.partenaire.application.ports.persistence;

import java.util.Optional;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;

public interface CompteMobileRepository {

    /** Chauffeur actif et/ou prospecteur actif portant ce numéro ; vide s'il n'a pas le droit de se connecter. */
    Optional<CompteMobile> eligible(String telephone);

    void lierKeycloak(String telephone, String keycloakUserId);
}
