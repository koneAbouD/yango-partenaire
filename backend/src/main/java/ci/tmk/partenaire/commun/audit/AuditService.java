package ci.tmk.partenaire.commun.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Traçabilité des actions sensibles (section 11), dont chaque appel d'écriture Yango.
 */
@Service
public class AuditService {

    private final JdbcClient jdbc;
    private final ObjectMapper objectMapper;

    AuditService(JdbcClient jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void tracer(String utilisateur, String action, String entite, Object avant, Object apres) {
        jdbc.sql("""
                INSERT INTO audit_log (utilisateur, action, entite, avant, apres)
                VALUES (:utilisateur, :action, :entite, CAST(:avant AS jsonb), CAST(:apres AS jsonb))
                """)
                .param("utilisateur", utilisateur)
                .param("action", action)
                .param("entite", entite)
                .param("avant", versJson(avant))
                .param("apres", versJson(apres))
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
