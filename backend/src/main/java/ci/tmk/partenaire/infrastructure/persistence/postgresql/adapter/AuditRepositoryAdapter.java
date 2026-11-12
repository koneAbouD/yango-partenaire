package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AuditRepositoryAdapter implements AuditRepository {

    private final JdbcClient jdbc;
    private final ObjectMapper objectMapper;

    AuditRepositoryAdapter(JdbcClient jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public void tracer(String utilisateur, String action, String entite, Object avant, Object apres) {
        jdbc.sql("""
                        INSERT INTO audit_log (utilisateur, action, entite, avant, apres)
                        VALUES (:utilisateur, :action, :entite, CAST(:avant AS jsonb), CAST(:apres AS jsonb))
                        """)
                .param("utilisateur", utilisateur).param("action", action).param("entite", entite)
                .param("avant", versJson(avant)).param("apres", versJson(apres))
                .update();
    }

    private String versJson(Object valeur) {
        if (valeur == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(valeur);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Sérialisation de l'audit impossible", e);
        }
    }
}
