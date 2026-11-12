package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.StatutOperationYango;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import org.springframework.jdbc.core.simple.JdbcClient;
import ci.tmk.partenaire.application.ports.persistence.OperationYangoRepository;
import org.springframework.stereotype.Repository;

@Repository
public class OperationYangoRepositoryAdapter implements OperationYangoRepository {

    private static final String COLONNES = """
            id, type, chauffeur_id, yango_driver_id, montant, idempotency_token, ref_interne, yango_id, version,
            statut, tentatives, relances, verifications, prochaine_action_le, alerte_emise, derniere_erreur,
            reference_manuelle, payload::text AS payload, cree_le, cree_par
            """;

    private final JdbcClient jdbc;

    OperationYangoRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean inserer(OperationYango op) {
        return jdbc.sql("""
                        INSERT INTO operation_yango (id, type, chauffeur_id, yango_driver_id, montant, idempotency_token,
                            ref_interne, statut, payload, cree_par)
                        VALUES (:id, :type, :chauffeurId, :yangoDriverId, :montant, :jeton, :ref, :statut,
                            CAST(:payload AS jsonb), :creePar)
                        ON CONFLICT (idempotency_token) DO NOTHING
                        """)
                .param("id", op.id())
                .param("type", op.type().name())
                .param("chauffeurId", op.chauffeurId())
                .param("yangoDriverId", op.yangoDriverId())
                .param("montant", op.montant())
                .param("jeton", op.idempotencyToken())
                .param("ref", op.refInterne())
                .param("statut", op.statut().name())
                .param("payload", op.payload())
                .param("creePar", op.creePar())
                .update() == 1;
    }

    @Override
    public Optional<OperationYango> findById(UUID id) {
        return jdbc.sql("SELECT " + COLONNES + " FROM operation_yango WHERE id = :id")
                .param("id", id).query(OperationYangoRepositoryAdapter::lire).optional();
    }

    @Override
    public Optional<OperationYango> findByIdPourMiseAJour(UUID id) {
        return jdbc.sql("SELECT " + COLONNES + " FROM operation_yango WHERE id = :id FOR UPDATE")
                .param("id", id).query(OperationYangoRepositoryAdapter::lire).optional();
    }

    @Override
    public Optional<OperationYango> findByJeton(String jeton) {
        return jdbc.sql("SELECT " + COLONNES + " FROM operation_yango WHERE idempotency_token = :jeton")
                .param("jeton", jeton).query(OperationYangoRepositoryAdapter::lire).optional();
    }

    @Override
    public List<OperationYango> aTraiter(StatutOperationYango statut, Instant maintenant, int limite) {
        return jdbc.sql("SELECT " + COLONNES + """
                         FROM operation_yango
                        WHERE statut = :statut AND prochaine_action_le <= :maintenant
                        ORDER BY prochaine_action_le, cree_le
                        LIMIT :limite
                        """)
                .param("statut", statut.name())
                .param("maintenant", Timestamp.from(maintenant))
                .param("limite", limite)
                .query(OperationYangoRepositoryAdapter::lire).list();
    }

    @Override
    public List<OperationYango> parStatuts(List<StatutOperationYango> statuts, int limite) {
        return jdbc.sql("SELECT " + COLONNES + """
                         FROM operation_yango WHERE statut IN (:statuts) ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("statuts", statuts.stream().map(Enum::name).toList())
                .param("limite", limite)
                .query(OperationYangoRepositoryAdapter::lire).list();
    }

    @Override
    public List<OperationYango> alertesEnCours(int limite) {
        return jdbc.sql("SELECT " + COLONNES + """
                         FROM operation_yango
                        WHERE alerte_emise AND statut IN ('A_ENVOYER', 'EN_COURS')
                        ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("limite", limite)
                .query(OperationYangoRepositoryAdapter::lire).list();
    }

    @Override
    public void enregistrerEnvoiEnCours(UUID id, String yangoId, int version, Instant prochaineVerification) {
        jdbc.sql("""
                        UPDATE operation_yango
                           SET statut = 'EN_COURS', yango_id = :yangoId, version = :version, verifications = 0,
                               prochaine_action_le = :prochaine, derniere_erreur = NULL, alerte_emise = false,
                               maj_le = now()
                         WHERE id = :id
                        """)
                .param("id", id).param("yangoId", yangoId).param("version", version)
                .param("prochaine", Timestamp.from(prochaineVerification))
                .update();
    }

    @Override
    public void enregistrerVerification(UUID id, int verifications, Instant prochaine, boolean alerte, String erreur) {
        jdbc.sql("""
                        UPDATE operation_yango
                           SET verifications = :verifications, prochaine_action_le = :prochaine,
                               alerte_emise = alerte_emise OR :alerte, derniere_erreur = :erreur, maj_le = now()
                         WHERE id = :id
                        """)
                .param("id", id).param("verifications", verifications)
                .param("prochaine", Timestamp.from(prochaine)).param("alerte", alerte).param("erreur", erreur)
                .update();
    }

    @Override
    public void enregistrerRenvoi(UUID id, int tentatives, Instant prochaine, boolean alerte, String erreur) {
        jdbc.sql("""
                        UPDATE operation_yango
                           SET tentatives = :tentatives, prochaine_action_le = :prochaine,
                               alerte_emise = alerte_emise OR :alerte, derniere_erreur = :erreur, maj_le = now()
                         WHERE id = :id
                        """)
                .param("id", id).param("tentatives", tentatives)
                .param("prochaine", Timestamp.from(prochaine)).param("alerte", alerte).param("erreur", erreur)
                .update();
    }

    @Override
    public void terminer(UUID id, StatutOperationYango statut, String yangoId, Integer version, String erreur,
                         String referenceManuelle) {
        jdbc.sql("""
                        UPDATE operation_yango
                           SET statut = :statut, yango_id = COALESCE(:yangoId, yango_id),
                               version = COALESCE(:version, version), derniere_erreur = :erreur,
                               reference_manuelle = COALESCE(:reference, reference_manuelle), maj_le = now()
                         WHERE id = :id
                        """)
                .param("id", id).param("statut", statut.name()).param("yangoId", yangoId)
                .param("version", version).param("erreur", erreur).param("reference", referenceManuelle)
                .update();
    }

    @Override
    public void passerEnSaisieManuelle(UUID id) {
        jdbc.sql("""
                        UPDATE operation_yango SET statut = 'SAISIE_MANUELLE', alerte_emise = true, maj_le = now()
                         WHERE id = :id
                        """)
                .param("id", id).update();
    }

    @Override
    public void relancer(UUID id, int relances, String nouveauJeton) {
        jdbc.sql("""
                        UPDATE operation_yango
                           SET statut = 'A_ENVOYER', relances = :relances, idempotency_token = :jeton,
                               tentatives = 0, verifications = 0, yango_id = NULL, version = NULL,
                               derniere_erreur = NULL, alerte_emise = false, prochaine_action_le = now(),
                               maj_le = now()
                         WHERE id = :id
                        """)
                .param("id", id).param("relances", relances).param("jeton", nouveauJeton).update();
    }

    private static OperationYango lire(ResultSet rs, int ligne) throws SQLException {
        return new OperationYango(
                rs.getObject("id", UUID.class),
                TypeOperationYango.valueOf(rs.getString("type")),
                rs.getObject("chauffeur_id", UUID.class),
                rs.getString("yango_driver_id"),
                rs.getObject("montant", Long.class),
                rs.getString("idempotency_token"),
                rs.getString("ref_interne"),
                rs.getString("yango_id"),
                rs.getObject("version", Integer.class),
                StatutOperationYango.valueOf(rs.getString("statut")),
                rs.getInt("tentatives"),
                rs.getInt("relances"),
                rs.getInt("verifications"),
                rs.getTimestamp("prochaine_action_le").toInstant(),
                rs.getBoolean("alerte_emise"),
                rs.getString("derniere_erreur"),
                rs.getString("reference_manuelle"),
                rs.getString("payload"),
                rs.getTimestamp("cree_le").toInstant(),
                rs.getString("cree_par"));
    }
}
