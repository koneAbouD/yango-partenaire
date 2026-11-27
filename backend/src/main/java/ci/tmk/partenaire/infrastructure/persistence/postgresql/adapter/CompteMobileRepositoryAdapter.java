package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class CompteMobileRepositoryAdapter implements CompteMobileRepository {

    private final JdbcClient jdbc;

    CompteMobileRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Chauffeur actif du parc (non licencié chez Yango) et/ou prospecteur actif portant le numéro. */
    @Override
    public Optional<CompteMobile> eligible(String telephone) {
        return jdbc.sql("""
                        SELECT (SELECT c.prenom FROM chauffeur c WHERE c.telephone = :t AND c.statut = 'ACTIF'
                                  AND COALESCE(c.work_status_yango, 'working') <> 'fired' LIMIT 1) AS prenom,
                               (SELECT c.nom FROM chauffeur c WHERE c.telephone = :t AND c.statut = 'ACTIF'
                                  AND COALESCE(c.work_status_yango, 'working') <> 'fired' LIMIT 1) AS nom_chauffeur,
                               EXISTS (SELECT 1 FROM chauffeur c WHERE c.telephone = :t AND c.statut = 'ACTIF'
                                  AND COALESCE(c.work_status_yango, 'working') <> 'fired') AS chauffeur,
                               (SELECT p.nom FROM prospecteur p WHERE p.telephone = :t AND p.statut = 'ACTIF') AS nom_prospecteur,
                               (SELECT m.keycloak_user_id FROM compte_mobile m WHERE m.telephone = :t) AS keycloak_user_id
                        """)
                .param("t", telephone)
                .query((rs, i) -> {
                    Set<String> roles = new LinkedHashSet<>();
                    if (rs.getBoolean("chauffeur")) {
                        roles.add(Roles.CHAUFFEUR);
                    }
                    String nomProspecteur = rs.getString("nom_prospecteur");
                    if (nomProspecteur != null) {
                        roles.add(Roles.PROSPECTEUR);
                    }
                    if (roles.isEmpty()) {
                        return null;
                    }
                    String prenom = rs.getString("prenom");
                    String nom = rs.getString("nom_chauffeur");
                    if (prenom == null && nom == null && nomProspecteur != null) {
                        // Le prospecteur n'a qu'un nom complet (« Inza Bamba ») : prénom puis nom de famille.
                        String[] parties = nomProspecteur.trim().split("\\s+", 2);
                        prenom = parties[0];
                        nom = parties.length > 1 ? parties[1] : null;
                    }
                    return new CompteMobile(telephone, prenom, nom, rs.getString("keycloak_user_id"), Set.copyOf(roles));
                })
                .optional();
    }

    @Override
    public void lierKeycloak(String telephone, String keycloakUserId) {
        jdbc.sql("""
                        INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)
                        ON CONFLICT (telephone) DO UPDATE SET keycloak_user_id = EXCLUDED.keycloak_user_id
                        """)
                .param("t", telephone).param("k", keycloakUserId).update();
    }
}
