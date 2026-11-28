package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.time.Instant;

import ci.tmk.partenaire.application.ports.persistence.TentativeConnexionRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class TentativeConnexionRepositoryAdapter implements TentativeConnexionRepository {

    private final JdbcClient jdbc;

    TentativeConnexionRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long compterParTelephone(String telephone, Instant depuis) {
        return jdbc.sql("SELECT COUNT(*) FROM tentative_connexion WHERE telephone = :t AND date >= :depuis")
                .param("t", telephone).param("depuis", LectureSql.horodatage(depuis)).query(Long.class).single();
    }

    @Override
    public long compterParIp(String ip, Instant depuis) {
        return jdbc.sql("SELECT COUNT(*) FROM tentative_connexion WHERE ip = :ip AND date >= :depuis")
                .param("ip", ip).param("depuis", LectureSql.horodatage(depuis)).query(Long.class).single();
    }

    @Override
    public void enregistrer(String telephone, String ip, Instant date) {
        jdbc.sql("INSERT INTO tentative_connexion (telephone, ip, date) VALUES (:t, :ip, :date)")
                .param("t", telephone).param("ip", ip).param("date", LectureSql.horodatage(date)).update();
    }

    @Override
    public void purgerAvant(Instant date) {
        jdbc.sql("DELETE FROM tentative_connexion WHERE date < :date")
                .param("date", LectureSql.horodatage(date)).update();
    }
}
