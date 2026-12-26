package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class SessionAppareilRepositoryAdapter implements SessionAppareilRepository {

    private final JdbcClient jdbc;

    SessionAppareilRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void fermerNumero(String telephone, Instant date) {
        jdbc.sql("""
                        INSERT INTO numero_ferme (telephone, ferme_le) VALUES (:t, :le)
                        ON CONFLICT (telephone) DO UPDATE SET ferme_le = EXCLUDED.ferme_le
                        """)
                .param("t", telephone).param("le", LectureSql.horodatage(date)).update();
    }

    @Override
    public Optional<Instant> numeroFermeLe(String telephone) {
        return jdbc.sql("SELECT ferme_le FROM numero_ferme WHERE telephone = :t").param("t", telephone)
                .query((rs, i) -> LectureSql.instant(rs, "ferme_le")).optional();
    }

    @Override
    public void remplacerTelephone(String telephone, Instant jetonsDepuis) {
        jdbc.sql("""
                        INSERT INTO telephone_remplace (telephone, jetons_depuis) VALUES (:t, :le)
                        ON CONFLICT (telephone) DO UPDATE SET jetons_depuis = EXCLUDED.jetons_depuis
                        """)
                .param("t", telephone).param("le", LectureSql.horodatage(jetonsDepuis)).update();
    }

    @Override
    public Optional<Instant> jetonsDepuis(String telephone) {
        return jdbc.sql("SELECT jetons_depuis FROM telephone_remplace WHERE telephone = :t").param("t", telephone)
                .query((rs, i) -> LectureSql.instant(rs, "jetons_depuis")).optional();
    }

    @Override
    public Optional<SessionAppareil.Presentation> parEmpreinteVerrouillee(String empreinte) {
        return jdbc.sql("""
                        SELECT *, CASE WHEN empreinte_courante = :e THEN 'COURANT'
                                       WHEN empreinte_proposee = :e THEN 'PROPOSE' ELSE 'RETIRE' END AS jeton
                        FROM session_appareil
                        WHERE empreinte_courante = :e OR empreinte_proposee = :e OR empreinte_retiree = :e
                        FOR UPDATE
                        """)
                .param("e", empreinte)
                .query((rs, i) -> new SessionAppareil.Presentation(lire(rs, i), SessionAppareil.Jeton.valueOf(rs.getString("jeton"))))
                .optional();
    }

    @Override
    public void inserer(SessionAppareil s, String empreinteCourante) {
        jdbc.sql("""
                        INSERT INTO session_appareil (id, telephone, appareil_id, appareil, empreinte_courante, cree_le,
                            utilisee_le, expire_le)
                        VALUES (:id, :t, :a, :appareil, :e, :cree, :utilisee, :expire)
                        """)
                .param("id", s.id()).param("t", s.telephone()).param("a", s.appareilId())
                .param("appareil", s.appareil()).param("e", empreinteCourante)
                .param("cree", LectureSql.horodatage(s.creeLe()))
                .param("utilisee", LectureSql.horodatage(s.utiliseeLe()))
                .param("expire", LectureSql.horodatage(s.expireLe()))
                .update();
    }

    @Override
    public void renouveler(UUID id, boolean promouvoir, String empreinteProposee, Instant utiliseeLe,
                           Instant expireLe) {
        String sql = promouvoir
                ? """
                  UPDATE session_appareil SET empreinte_retiree = empreinte_courante,
                      empreinte_courante = empreinte_proposee, empreinte_proposee = :p,
                      utilisee_le = :u, expire_le = :x
                  WHERE id = :id
                  """
                : "UPDATE session_appareil SET empreinte_proposee = :p, utilisee_le = :u, expire_le = :x WHERE id = :id";
        jdbc.sql(sql).param("id", id).param("p", empreinteProposee).param("u", LectureSql.horodatage(utiliseeLe))
                .param("x", LectureSql.horodatage(expireLe)).update();
    }

    @Override
    public void revoquer(UUID id, Instant date, SessionAppareil.MotifRevocation motif, String par) {
        jdbc.sql("""
                        UPDATE session_appareil SET revoquee_le = :le, motif_revocation = :m, revoquee_par = :par
                        WHERE id = :id AND revoquee_le IS NULL
                        """)
                .param("id", id).param("le", LectureSql.horodatage(date)).param("m", motif.name()).param("par", par)
                .update();
    }

    @Override
    public int revoquerOuvertes(String telephone, Instant date, SessionAppareil.MotifRevocation motif, String par) {
        return jdbc.sql("""
                        UPDATE session_appareil SET revoquee_le = :le, motif_revocation = :m, revoquee_par = :par
                        WHERE telephone = :t AND revoquee_le IS NULL
                        """)
                .param("t", telephone).param("le", LectureSql.horodatage(date)).param("m", motif.name())
                .param("par", par).update();
    }

    @Override
    public Optional<SessionAppareil> parId(UUID id) {
        return jdbc.sql("SELECT * FROM session_appareil WHERE id = :id").param("id", id)
                .query(SessionAppareilRepositoryAdapter::lire).optional();
    }

    @Override
    public List<SessionAppareil> parTelephone(String telephone, int limite) {
        return jdbc.sql("SELECT * FROM session_appareil WHERE telephone = :t ORDER BY cree_le DESC LIMIT :n")
                .param("t", telephone).param("n", limite).query(SessionAppareilRepositoryAdapter::lire).list();
    }

    private static SessionAppareil lire(ResultSet rs, int i) throws SQLException {
        String motif = rs.getString("motif_revocation");
        return new SessionAppareil(rs.getObject("id", UUID.class), rs.getString("telephone"),
                rs.getString("appareil_id"), rs.getString("appareil"), LectureSql.instant(rs, "cree_le"),
                LectureSql.instant(rs, "utilisee_le"), LectureSql.instant(rs, "expire_le"),
                LectureSql.instant(rs, "revoquee_le"),
                motif == null ? null : SessionAppareil.MotifRevocation.valueOf(motif), rs.getString("revoquee_par"));
    }
}
