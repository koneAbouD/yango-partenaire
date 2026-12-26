package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.DemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.MotifDemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.StatutDemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.Valideur;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ValidationConnexionRepositoryAdapter implements ValidationConnexionRepository {

    private final JdbcClient jdbc;

    ValidationConnexionRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean appareilConnu(String telephone, String appareilId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM appareil_connu WHERE telephone = :t AND appareil_id = :a)")
                .param("t", telephone).param("a", appareilId).query(Boolean.class).single();
    }

    @Override
    public void enregistrerAppareil(String telephone, String appareilId, Instant date, String validePar) {
        jdbc.sql("""
                        INSERT INTO appareil_connu (telephone, appareil_id, valide_le, valide_par)
                        VALUES (:t, :a, :d, :par) ON CONFLICT (telephone, appareil_id) DO NOTHING
                        """)
                .param("t", telephone).param("a", appareilId).param("d", LectureSql.horodatage(date))
                .param("par", validePar).update();
    }

    @Override
    public void oublierAppareil(String telephone, String appareilId) {
        jdbc.sql("DELETE FROM appareil_connu WHERE telephone = :t AND appareil_id = :a")
                .param("t", telephone).param("a", appareilId).update();
        // Acceptée pour un autre motif mais pas encore suivie : elle rendrait le téléphone connu sans l'administrateur.
        jdbc.sql("""
                        UPDATE demande_connexion SET statut = 'EXPIREE'
                        WHERE telephone = :t AND appareil_id = :a AND statut IN ('EN_ATTENTE', 'ACCEPTEE')
                        """)
                .param("t", telephone).param("a", appareilId).update();
    }

    @Override
    public int garderSeulAppareil(String telephone, String appareilId) {
        jdbc.sql("""
                        UPDATE demande_connexion SET statut = 'EXPIREE'
                        WHERE telephone = :t AND appareil_id <> :a AND statut IN ('EN_ATTENTE', 'ACCEPTEE')
                        """)
                .param("t", telephone).param("a", appareilId).update();
        return jdbc.sql("DELETE FROM appareil_connu WHERE telephone = :t AND appareil_id <> :a")
                .param("t", telephone).param("a", appareilId).update();
    }

    @Override
    public boolean appareilDejaUtilise(String telephone, String appareilId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM session_appareil WHERE telephone = :t AND appareil_id = :a)")
                .param("t", telephone).param("a", appareilId).query(Boolean.class).single();
    }

    @Override
    public void oublierAppareils(String telephone) {
        jdbc.sql("DELETE FROM appareil_connu WHERE telephone = :t").param("t", telephone).update();
        // Acceptée mais pas encore suivie : elle ouvrirait une session et autoriserait de nouveau le téléphone.
        jdbc.sql("""
                        UPDATE demande_connexion SET statut = 'EXPIREE'
                        WHERE telephone = :t AND statut IN ('EN_ATTENTE', 'ACCEPTEE')
                        """)
                .param("t", telephone).update();
    }

    @Override
    public Optional<Valideur> valideurProspecteur(String telephone) {
        // Chauffeur inscrit par un prospecteur actif : ce prospecteur.
        Optional<Valideur> inscripteur = jdbc.sql("""
                        SELECT p.id, p.nom FROM chauffeur c JOIN prospecteur p ON p.id = c.prospecteur_id
                        WHERE c.telephone = :t AND c.statut = 'ACTIF' AND p.statut = 'ACTIF'
                        ORDER BY c.cree_le LIMIT 1
                        """)
                .param("t", telephone)
                .query((rs, i) -> Valideur.prospecteur(rs.getObject("id", UUID.class), rs.getString("nom")))
                .optional();
        if (inscripteur.isPresent()) {
            return inscripteur;
        }
        // Prospecteur rattaché à un superviseur actif : ce superviseur.
        return jdbc.sql("""
                        SELECT s.id, s.nom FROM prospecteur p JOIN prospecteur s ON s.id = p.superviseur_id
                        WHERE p.telephone = :t AND s.statut = 'ACTIF'
                        """)
                .param("t", telephone)
                .query((rs, i) -> Valideur.prospecteur(rs.getObject("id", UUID.class), rs.getString("nom")))
                .optional();
    }

    @Override
    public void inserer(DemandeConnexion d) {
        jdbc.sql("""
                        INSERT INTO demande_connexion (id, telephone, appareil_id, appareil, nom_demandeur, role_demandeur,
                            valideur_type, valideur_prospecteur_id, valideur_nom, empreinte_jeton, statut, cree_le,
                            expire_le, motif)
                        VALUES (:id, :t, :a, :appareil, :nom, :role, :vType, :vId, :vNom, :empreinte, :statut, :cree,
                            :expire, :motif)
                        """)
                .param("id", d.id()).param("t", d.telephone()).param("a", d.appareilId())
                .param("appareil", d.appareil()).param("nom", d.nomDemandeur()).param("role", d.roleDemandeur())
                .param("vType", d.valideur().type().name()).param("vId", d.valideur().prospecteurId())
                .param("vNom", d.valideur().nom()).param("empreinte", d.empreinteJeton())
                .param("statut", d.statut().name()).param("cree", LectureSql.horodatage(d.creeLe()))
                .param("expire", LectureSql.horodatage(d.expireLe())).param("motif", d.motif().name())
                .update();
    }

    @Override
    public void remplacerEnAttente(String telephone, String appareilId) {
        jdbc.sql("""
                        UPDATE demande_connexion SET statut = 'EXPIREE'
                        WHERE telephone = :t AND appareil_id = :a AND statut = 'EN_ATTENTE'
                        """)
                .param("t", telephone).param("a", appareilId).update();
    }

    @Override
    public Optional<DemandeConnexion> parIdVerrouille(UUID id) {
        return jdbc.sql("SELECT * FROM demande_connexion WHERE id = :id FOR UPDATE")
                .param("id", id).query(ValidationConnexionRepositoryAdapter::lire).optional();
    }

    @Override
    public void changerStatut(UUID id, StatutDemandeConnexion statut, Instant decideLe, String decidePar) {
        jdbc.sql("""
                        UPDATE demande_connexion SET statut = :statut,
                            decide_le = COALESCE(:le, decide_le), decide_par = COALESCE(:par, decide_par)
                        WHERE id = :id
                        """)
                .param("id", id).param("statut", statut.name())
                .param("le", decideLe == null ? null : LectureSql.horodatage(decideLe)).param("par", decidePar)
                .update();
    }

    @Override
    public List<DemandeConnexion> enAttentePourProspecteur(UUID prospecteurId, Instant maintenant) {
        return jdbc.sql("""
                        SELECT * FROM demande_connexion
                        WHERE statut = 'EN_ATTENTE' AND expire_le > :maintenant AND valideur_prospecteur_id = :p
                        ORDER BY cree_le
                        """)
                .param("maintenant", LectureSql.horodatage(maintenant)).param("p", prospecteurId)
                .query(ValidationConnexionRepositoryAdapter::lire).list();
    }

    @Override
    public List<DemandeConnexion> enAttentePourGestion(Instant maintenant) {
        // La gestion voit toutes les demandes ouvertes : elle reprend la main si un prospecteur ne répond pas.
        return jdbc.sql("""
                        SELECT * FROM demande_connexion WHERE statut = 'EN_ATTENTE' AND expire_le > :maintenant
                        ORDER BY (valideur_type = 'GESTION') DESC, cree_le
                        """)
                .param("maintenant", LectureSql.horodatage(maintenant))
                .query(ValidationConnexionRepositoryAdapter::lire).list();
    }

    private static DemandeConnexion lire(ResultSet rs, int i) throws SQLException {
        Valideur valideur = "PROSPECTEUR".equals(rs.getString("valideur_type"))
                ? Valideur.prospecteur(rs.getObject("valideur_prospecteur_id", UUID.class), rs.getString("valideur_nom"))
                : Valideur.GESTION;
        return new DemandeConnexion(
                rs.getObject("id", UUID.class), rs.getString("telephone"), rs.getString("appareil_id"),
                rs.getString("appareil"), rs.getString("nom_demandeur"), rs.getString("role_demandeur"), valideur,
                rs.getString("empreinte_jeton"), StatutDemandeConnexion.valueOf(rs.getString("statut")),
                rs.getTimestamp("cree_le").toInstant(), rs.getTimestamp("expire_le").toInstant(),
                rs.getTimestamp("decide_le") == null ? null : rs.getTimestamp("decide_le").toInstant(),
                rs.getString("decide_par"), MotifDemandeConnexion.valueOf(rs.getString("motif")));
    }
}
