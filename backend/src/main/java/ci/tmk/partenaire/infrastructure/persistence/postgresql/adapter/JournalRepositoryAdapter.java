package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.EcartSolde;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.comptabilite.Sens;
import ci.tmk.partenaire.application.domain.comptabilite.SoldeChauffeur;
import ci.tmk.partenaire.application.exception.ExceptionComptable;
import ci.tmk.partenaire.application.ports.persistence.JournalRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JournalRepositoryAdapter implements JournalRepository {

    private final JdbcClient jdbc;

    JournalRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insererPiece(UUID pieceId, PieceComptable piece) {
        try {
            jdbc.sql("""
                            INSERT INTO piece_comptable (id, type_operation, ref_operation, libelle, cree_par)
                            VALUES (:id, :type, :ref, :libelle, :par)
                            """)
                    .param("id", pieceId).param("type", piece.typeOperation()).param("ref", piece.refOperation())
                    .param("libelle", piece.libelle()).param("par", piece.creePar())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new ExceptionComptable("Opération déjà comptabilisée : " + piece.typeOperation() + " "
                    + piece.refOperation());
        }
        for (LigneEcriture ligne : piece.lignes()) {
            jdbc.sql("""
                            INSERT INTO ecriture_journal (piece_id, compte, sens, montant, type_operation, ref_operation, cree_par)
                            VALUES (:piece, :compte, :sens, :montant, :type, :ref, :par)
                            """)
                    .param("piece", pieceId).param("compte", ligne.compte()).param("sens", ligne.sens().code())
                    .param("montant", ligne.montant()).param("type", piece.typeOperation())
                    .param("ref", piece.refOperation()).param("par", piece.creePar())
                    .update();
        }
    }

    @Override
    public List<LigneEcriture> lignesDePiece(UUID pieceId) {
        return jdbc.sql("SELECT compte, sens, montant FROM ecriture_journal WHERE piece_id = :piece ORDER BY id")
                .param("piece", pieceId)
                .query((rs, i) -> new LigneEcriture(rs.getString("compte"), Sens.depuisCode(rs.getString("sens")),
                        rs.getLong("montant")))
                .list();
    }

    @Override
    public long solde(String compte) {
        return jdbc.sql("""
                        SELECT COALESCE(SUM(CASE sens WHEN 'D' THEN montant ELSE -montant END), 0)
                          FROM ecriture_journal WHERE compte = :compte
                        """)
                .param("compte", compte).query(Long.class).single();
    }

    @Override
    public void ajusterEncours(UUID chauffeurId, long delta) {
        jdbc.sql("""
                        INSERT INTO solde_chauffeur (chauffeur_id, encours, maj_le) VALUES (:id, :delta, now())
                        ON CONFLICT (chauffeur_id) DO UPDATE
                           SET encours = solde_chauffeur.encours + EXCLUDED.encours, maj_le = now()
                        """)
                .param("id", chauffeurId).param("delta", delta).update();
    }

    @Override
    public SoldeChauffeur verrouillerSolde(UUID chauffeurId) {
        jdbc.sql("INSERT INTO solde_chauffeur (chauffeur_id) VALUES (:id) ON CONFLICT (chauffeur_id) DO NOTHING")
                .param("id", chauffeurId).update();
        return jdbc.sql("SELECT encours, en_attente FROM solde_chauffeur WHERE chauffeur_id = :id FOR UPDATE")
                .param("id", chauffeurId)
                .query((rs, i) -> new SoldeChauffeur(chauffeurId, rs.getLong("encours"), rs.getLong("en_attente")))
                .single();
    }

    @Override
    public Optional<SoldeChauffeur> lireSolde(UUID chauffeurId) {
        return jdbc.sql("SELECT encours, en_attente FROM solde_chauffeur WHERE chauffeur_id = :id")
                .param("id", chauffeurId)
                .query((rs, i) -> new SoldeChauffeur(chauffeurId, rs.getLong("encours"), rs.getLong("en_attente")))
                .optional();
    }

    @Override
    public int ajusterEnAttente(UUID chauffeurId, long delta) {
        return jdbc.sql("""
                        UPDATE solde_chauffeur SET en_attente = en_attente + :delta, maj_le = now()
                         WHERE chauffeur_id = :id
                        """)
                .param("id", chauffeurId).param("delta", delta).update();
    }

    @Override
    public void creerSoldeEnAttente(UUID chauffeurId, long enAttente) {
        jdbc.sql("INSERT INTO solde_chauffeur (chauffeur_id, en_attente) VALUES (:id, :delta)")
                .param("id", chauffeurId).param("delta", enAttente).update();
    }

    @Override
    public List<EcartSolde> ecartsProjection() {
        return jdbc.sql("""
                        WITH journal AS (
                            SELECT CAST(substring(compte FROM 5) AS uuid) AS chauffeur_id,
                                   SUM(CASE sens WHEN 'D' THEN montant ELSE -montant END) AS encours
                              FROM ecriture_journal
                             WHERE compte LIKE '411-%'
                             GROUP BY compte
                        )
                        SELECT COALESCE(s.chauffeur_id, j.chauffeur_id) AS chauffeur_id,
                               COALESCE(s.encours, 0) AS projection,
                               COALESCE(j.encours, 0) AS journal
                          FROM solde_chauffeur s
                          FULL OUTER JOIN journal j ON j.chauffeur_id = s.chauffeur_id
                         WHERE COALESCE(s.encours, 0) <> COALESCE(j.encours, 0)
                        """)
                .query((rs, i) -> new EcartSolde(rs.getObject("chauffeur_id", UUID.class),
                        rs.getLong("projection"), rs.getLong("journal")))
                .list();
    }
}
