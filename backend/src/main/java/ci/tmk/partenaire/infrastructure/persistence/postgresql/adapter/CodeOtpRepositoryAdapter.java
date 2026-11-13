package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.CodeOtp;
import ci.tmk.partenaire.application.ports.persistence.CodeOtpRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class CodeOtpRepositoryAdapter implements CodeOtpRepository {

    private final JdbcClient jdbc;

    CodeOtpRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long compterEmisDepuis(String telephone, Instant depuis) {
        return jdbc.sql("SELECT COUNT(*) FROM code_otp WHERE telephone = :t AND cree_le >= :depuis")
                .param("t", telephone).param("depuis", LectureSql.horodatage(depuis)).query(Long.class).single();
    }

    @Override
    public void invaliderActifs(String telephone) {
        jdbc.sql("UPDATE code_otp SET consomme = true WHERE telephone = :t AND NOT consomme")
                .param("t", telephone).update();
    }

    @Override
    public void inserer(CodeOtp c) {
        jdbc.sql("""
                        INSERT INTO code_otp (id, telephone, empreinte, expire_le, tentatives, consomme, cree_le)
                        VALUES (:id, :t, :e, :expire, :tentatives, :consomme, :cree)
                        """)
                .param("id", c.id()).param("t", c.telephone()).param("e", c.empreinte())
                .param("expire", LectureSql.horodatage(c.expireLe())).param("tentatives", c.tentatives())
                .param("consomme", c.consomme()).param("cree", LectureSql.horodatage(c.creeLe())).update();
    }

    @Override
    public Optional<CodeOtp> dernierActif(String telephone) {
        return jdbc.sql("""
                        SELECT * FROM code_otp WHERE telephone = :t AND NOT consomme
                         ORDER BY cree_le DESC LIMIT 1 FOR UPDATE
                        """)
                .param("t", telephone)
                .query((rs, i) -> new CodeOtp(rs.getObject("id", UUID.class), rs.getString("telephone"),
                        rs.getString("empreinte"), LectureSql.instant(rs, "expire_le"), rs.getInt("tentatives"),
                        rs.getBoolean("consomme"), LectureSql.instant(rs, "cree_le")))
                .optional();
    }

    @Override
    public void enregistrerTentative(UUID id, int tentatives) {
        jdbc.sql("UPDATE code_otp SET tentatives = :n WHERE id = :id").param("id", id).param("n", tentatives).update();
    }

    @Override
    public void consommer(UUID id) {
        jdbc.sql("UPDATE code_otp SET consomme = true WHERE id = :id").param("id", id).update();
    }
}
