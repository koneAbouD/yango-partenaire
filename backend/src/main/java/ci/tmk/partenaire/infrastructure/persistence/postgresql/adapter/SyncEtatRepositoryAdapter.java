package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.SyncEtat;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class SyncEtatRepositoryAdapter implements SyncEtatRepository {

    private final JdbcClient jdbc;

    SyncEtatRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<SyncEtat> findByFlux(FluxSync flux) {
        return jdbc.sql("SELECT * FROM sync_etat WHERE flux = :flux").param("flux", flux.name())
                .query(SyncEtatRepositoryAdapter::lire).optional();
    }

    @Override
    public List<SyncEtat> findAll() {
        return jdbc.sql("SELECT * FROM sync_etat").query(SyncEtatRepositoryAdapter::lire).list();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enregistrerSucces(FluxSync flux, Instant fenetreDebut, Instant fenetreFin, String curseur,
                                  Instant maintenant) {
        jdbc.sql("""
                        INSERT INTO sync_etat (flux, curseur, fenetre_debut, fenetre_fin, dernier_succes)
                        VALUES (:flux, :curseur, :debut, :fin, :maintenant)
                        ON CONFLICT (flux) DO UPDATE
                           SET curseur = EXCLUDED.curseur, fenetre_debut = EXCLUDED.fenetre_debut,
                               fenetre_fin = EXCLUDED.fenetre_fin, dernier_succes = EXCLUDED.dernier_succes
                        """)
                .param("flux", flux.name()).param("curseur", curseur)
                .param("debut", LectureSql.horodatage(fenetreDebut)).param("fin", LectureSql.horodatage(fenetreFin))
                .param("maintenant", Timestamp.from(maintenant))
                .update();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enregistrerErreur(FluxSync flux, String erreur, Instant maintenant) {
        jdbc.sql("""
                        INSERT INTO sync_etat (flux, derniere_erreur, derniere_erreur_le)
                        VALUES (:flux, :erreur, :maintenant)
                        ON CONFLICT (flux) DO UPDATE
                           SET derniere_erreur = EXCLUDED.derniere_erreur,
                               derniere_erreur_le = EXCLUDED.derniere_erreur_le
                        """)
                .param("flux", flux.name()).param("erreur", erreur).param("maintenant", Timestamp.from(maintenant))
                .update();
    }

    private static SyncEtat lire(ResultSet rs, int ligne) throws SQLException {
        return new SyncEtat(FluxSync.valueOf(rs.getString("flux")), rs.getString("curseur"),
                LectureSql.instant(rs, "fenetre_debut"), LectureSql.instant(rs, "fenetre_fin"),
                LectureSql.instant(rs, "dernier_succes"), rs.getString("derniere_erreur"),
                LectureSql.instant(rs, "derniere_erreur_le"));
    }
}
