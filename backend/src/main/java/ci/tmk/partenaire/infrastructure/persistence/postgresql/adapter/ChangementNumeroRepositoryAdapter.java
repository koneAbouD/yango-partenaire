package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.AncienNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Origine;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Statut;
import ci.tmk.partenaire.application.ports.persistence.ChangementNumeroRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ChangementNumeroRepositoryAdapter implements ChangementNumeroRepository {

    private final JdbcClient jdbc;

    ChangementNumeroRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void inserer(DemandeChangementNumero d) {
        jdbc.sql("""
                        INSERT INTO changement_numero (id, chauffeur_id, ancien_telephone, nouveau_telephone, origine,
                            appareil_id, demande_par, statut, cree_le, expire_le)
                        VALUES (:id, :c, :ancien, :nouveau, :origine, :appareil, :par, :statut, :cree, :expire)
                        """)
                .param("id", d.id()).param("c", d.chauffeurId()).param("ancien", d.ancienTelephone())
                .param("nouveau", d.nouveauTelephone()).param("origine", d.origine().name())
                .param("appareil", d.appareilId()).param("par", d.demandePar()).param("statut", d.statut().name())
                .param("cree", LectureSql.horodatage(d.creeLe())).param("expire", LectureSql.horodatage(d.expireLe()))
                .update();
    }

    @Override
    public Optional<DemandeChangementNumero> parIdVerrouille(UUID id) {
        return jdbc.sql("SELECT * FROM changement_numero WHERE id = :id FOR UPDATE").param("id", id)
                .query(ChangementNumeroRepositoryAdapter::lire).optional();
    }

    @Override
    public Optional<DemandeChangementNumero> derniere(UUID chauffeurId) {
        return jdbc.sql("SELECT * FROM changement_numero WHERE chauffeur_id = :c ORDER BY cree_le DESC LIMIT 1")
                .param("c", chauffeurId).query(ChangementNumeroRepositoryAdapter::lire).optional();
    }

    @Override
    public boolean nouveauNumeroReserve(String telephone) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM changement_numero
                                        WHERE nouveau_telephone = :t AND statut IN ('EN_ATTENTE', 'EN_COURS'))
                        """)
                .param("t", telephone).query(Boolean.class).single();
    }

    @Override
    public Optional<Instant> dernierChangement(UUID chauffeurId) {
        return jdbc.sql("""
                        SELECT traite_le FROM changement_numero WHERE chauffeur_id = :c AND statut = 'ACCEPTEE'
                         ORDER BY traite_le DESC LIMIT 1
                        """)
                .param("c", chauffeurId).query(Timestamp.class).optional().map(Timestamp::toInstant);
    }

    @Override
    public List<DemandeChangementNumero> ouvertes(Instant maintenant) {
        return jdbc.sql("""
                        SELECT * FROM changement_numero
                         WHERE statut = 'EN_COURS' OR (statut = 'EN_ATTENTE' AND expire_le > :maintenant)
                         ORDER BY cree_le
                        """)
                .param("maintenant", LectureSql.horodatage(maintenant))
                .query(ChangementNumeroRepositoryAdapter::lire).list();
    }

    @Override
    public void expirer(Instant maintenant) {
        jdbc.sql("""
                        UPDATE changement_numero SET statut = 'EXPIREE'
                         WHERE statut = 'EN_ATTENTE' AND expire_le <= :maintenant
                        """)
                .param("maintenant", LectureSql.horodatage(maintenant)).update();
    }

    @Override
    public void changerStatut(UUID id, Statut statut, Instant date, String par, String motif) {
        jdbc.sql("""
                        UPDATE changement_numero SET statut = :statut, traite_le = :le, traite_par = :par,
                            motif = COALESCE(CAST(:motif AS VARCHAR), motif)
                         WHERE id = :id
                        """)
                .param("id", id).param("statut", statut.name()).param("le", LectureSql.horodatage(date))
                .param("par", par).param("motif", motif).update();
    }

    @Override
    public void mettreEnCours(UUID id, AncienNumero ancienNumero, String motif, Instant date, String par) {
        jdbc.sql("""
                        UPDATE changement_numero SET statut = 'EN_COURS', ancien_numero = :ancien, motif = :motif,
                            traite_le = :le, traite_par = :par
                         WHERE id = :id
                        """)
                .param("id", id).param("ancien", ancienNumero.name()).param("motif", motif)
                .param("le", LectureSql.horodatage(date)).param("par", par).update();
    }

    @Override
    public void remettreEnAttente(UUID id, Instant reserveeLe) {
        jdbc.sql("""
                        UPDATE changement_numero SET statut = 'EN_ATTENTE', ancien_numero = NULL, motif = NULL,
                            traite_le = NULL, traite_par = NULL
                         WHERE id = :id AND statut = 'EN_COURS' AND traite_le = :le
                        """)
                .param("id", id).param("le", LectureSql.horodatage(reserveeLe)).update();
    }

    @Override
    public int compterDuChauffeur(UUID chauffeurId, Instant depuis) {
        return jdbc.sql("""
                        SELECT count(*) FROM changement_numero
                         WHERE chauffeur_id = :c AND origine = 'APPLICATION' AND cree_le > :depuis
                        """)
                .param("c", chauffeurId).param("depuis", LectureSql.horodatage(depuis)).query(Integer.class).single();
    }

    @Override
    public void enregistrerEssai(UUID id, int essais) {
        jdbc.sql("UPDATE changement_numero SET essais = :n WHERE id = :id").param("n", essais).param("id", id).update();
    }

    private static DemandeChangementNumero lire(ResultSet rs, int ligne) throws SQLException {
        return new DemandeChangementNumero(rs.getObject("id", UUID.class), rs.getObject("chauffeur_id", UUID.class),
                rs.getString("ancien_telephone"), rs.getString("nouveau_telephone"),
                Origine.valueOf(rs.getString("origine")), rs.getString("appareil_id"), rs.getString("demande_par"),
                Statut.valueOf(rs.getString("statut")), LectureSql.instant(rs, "cree_le"),
                LectureSql.instant(rs, "expire_le"), rs.getInt("essais"), rs.getString("motif"),
                LectureSql.instant(rs, "traite_le"), rs.getString("traite_par"));
    }
}
