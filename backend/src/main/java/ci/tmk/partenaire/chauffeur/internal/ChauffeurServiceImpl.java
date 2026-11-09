package ci.tmk.partenaire.chauffeur.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.chauffeur.ChauffeurService;
import ci.tmk.partenaire.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.chauffeur.FiltreChauffeurs;
import ci.tmk.partenaire.chauffeur.StatutChauffeur;
import ci.tmk.partenaire.commun.ExceptionMetier;
import ci.tmk.partenaire.commun.RessourceIntrouvableException;
import ci.tmk.partenaire.commun.audit.AuditService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ChauffeurServiceImpl implements ChauffeurService {

    private static final String COLONNES = """
            id, yango_driver_id, prenom, nom, telephone, statut, work_status_yango, work_status_depuis,
            current_status_yango, work_rule_id, solde_yango, limite_solde_yango, niveau, plafond_personnalise,
            retenue_autorisee, prospecteur_id, parrain_id, maj_yango_le
            """;

    private final JdbcClient jdbc;
    private final AuditService audit;

    ChauffeurServiceImpl(JdbcClient jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public FicheChauffeur lire(UUID chauffeurId) {
        return jdbc.sql("SELECT " + COLONNES + " FROM chauffeur WHERE id = :id")
                .param("id", chauffeurId)
                .query(ChauffeurServiceImpl::lireLigne).optional()
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", chauffeurId));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FicheChauffeur> parTelephone(String telephone) {
        if (telephone == null || telephone.isBlank()) {
            return Optional.empty();
        }
        return jdbc.sql("SELECT " + COLONNES + " FROM chauffeur WHERE telephone = :tel ORDER BY cree_le LIMIT 1")
                .param("tel", SynchronisationChauffeurs.normaliserTelephone(telephone))
                .query(ChauffeurServiceImpl::lireLigne).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FicheChauffeur> rechercher(FiltreChauffeurs filtre) {
        StringBuilder sql = new StringBuilder("SELECT " + COLONNES + " FROM chauffeur WHERE true");
        Map<String, Object> params = new HashMap<>();
        if (filtre.statut() != null) {
            sql.append(" AND statut = :statut");
            params.put("statut", filtre.statut().name());
        }
        if (filtre.niveau() != null) {
            sql.append(" AND niveau = :niveau");
            params.put("niveau", filtre.niveau());
        }
        if (filtre.workStatus() != null) {
            sql.append(" AND work_status_yango = :workStatus");
            params.put("workStatus", filtre.workStatus());
        }
        if (filtre.texte() != null && !filtre.texte().isBlank()) {
            sql.append(" AND (nom ILIKE :texte OR prenom ILIKE :texte OR telephone LIKE :texte)");
            params.put("texte", "%" + filtre.texte().trim() + "%");
        }
        sql.append(" ORDER BY nom, prenom, id LIMIT :limite OFFSET :offset");
        params.put("limite", Math.min(Math.max(filtre.limite(), 1), 500));
        params.put("offset", Math.max(filtre.offset(), 0));
        return jdbc.sql(sql.toString()).params(params).query(ChauffeurServiceImpl::lireLigne).list();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, UUID> idsParYangoDriverId(Collection<String> yangoDriverIds) {
        if (yangoDriverIds.isEmpty()) {
            return Map.of();
        }
        Map<String, UUID> resultat = new HashMap<>();
        jdbc.sql("SELECT yango_driver_id, id FROM chauffeur WHERE yango_driver_id IN (:ids)")
                .param("ids", new ArrayList<>(yangoDriverIds))
                .query(rs -> {
                    resultat.put(rs.getString("yango_driver_id"), rs.getObject("id", UUID.class));
                });
        return resultat;
    }

    @Override
    @Transactional
    public FicheChauffeur modifierCredit(UUID chauffeurId, Long plafondPersonnalise, boolean retenueAutorisee,
                                         String par) {
        if (plafondPersonnalise != null && plafondPersonnalise < 0) {
            throw new ExceptionMetier("PLAFOND_INVALIDE", "Le plafond ne peut pas être négatif");
        }
        FicheChauffeur avant = lire(chauffeurId);
        jdbc.sql("UPDATE chauffeur SET plafond_personnalise = :plafond, retenue_autorisee = :retenue WHERE id = :id")
                .param("plafond", plafondPersonnalise).param("retenue", retenueAutorisee).param("id", chauffeurId)
                .update();
        audit.tracer(par, "CHAUFFEUR_CREDIT", "chauffeur:" + chauffeurId,
                Map.of("plafond", String.valueOf(avant.plafondPersonnalise()), "retenue", avant.retenueAutorisee()),
                Map.of("plafond", String.valueOf(plafondPersonnalise), "retenue", retenueAutorisee));
        return lire(chauffeurId);
    }

    private static Instant instant(ResultSet rs, String colonne) throws SQLException {
        Timestamp ts = rs.getTimestamp(colonne);
        return ts == null ? null : ts.toInstant();
    }

    private static FicheChauffeur lireLigne(ResultSet rs, int ligne) throws SQLException {
        return new FicheChauffeur(
                rs.getObject("id", UUID.class),
                rs.getString("yango_driver_id"),
                rs.getString("prenom"),
                rs.getString("nom"),
                rs.getString("telephone"),
                StatutChauffeur.valueOf(rs.getString("statut")),
                rs.getString("work_status_yango"),
                instant(rs, "work_status_depuis"),
                rs.getString("current_status_yango"),
                rs.getString("work_rule_id"),
                rs.getObject("solde_yango", Long.class),
                rs.getObject("limite_solde_yango", Long.class),
                rs.getString("niveau"),
                rs.getObject("plafond_personnalise", Long.class),
                rs.getBoolean("retenue_autorisee"),
                rs.getObject("prospecteur_id", UUID.class),
                rs.getObject("parrain_id", UUID.class),
                instant(rs, "maj_yango_le"));
    }
}
