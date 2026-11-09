package ci.tmk.partenaire.comptabilite.internal;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import ci.tmk.partenaire.commun.RessourceIntrouvableException;
import ci.tmk.partenaire.comptabilite.Comptes;
import ci.tmk.partenaire.comptabilite.EcartSolde;
import ci.tmk.partenaire.comptabilite.ExceptionComptable;
import ci.tmk.partenaire.comptabilite.JournalComptable;
import ci.tmk.partenaire.comptabilite.LigneEcriture;
import ci.tmk.partenaire.comptabilite.PieceComptable;
import ci.tmk.partenaire.comptabilite.Sens;
import ci.tmk.partenaire.comptabilite.SoldeChauffeur;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JournalComptableImpl implements JournalComptable {

    static final String CONTRE_PASSATION = "CONTRE_PASSATION";

    private final JdbcClient jdbc;

    JournalComptableImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public UUID enregistrer(PieceComptable piece) {
        UUID pieceId = UUID.randomUUID();
        try {
            jdbc.sql("""
                            INSERT INTO piece_comptable (id, type_operation, ref_operation, libelle, cree_par)
                            VALUES (:id, :type, :ref, :libelle, :par)
                            """)
                    .param("id", pieceId)
                    .param("type", piece.typeOperation())
                    .param("ref", piece.refOperation())
                    .param("libelle", piece.libelle())
                    .param("par", piece.creePar())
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
                    .param("piece", pieceId)
                    .param("compte", ligne.compte())
                    .param("sens", ligne.sens().code())
                    .param("montant", ligne.montant())
                    .param("type", piece.typeOperation())
                    .param("ref", piece.refOperation())
                    .param("par", piece.creePar())
                    .update();
        }
        mettreAJourProjection(piece.lignes());
        return pieceId;
    }

    @Override
    @Transactional
    public UUID contrePasser(UUID pieceId, String motif, String par) {
        if (motif == null || motif.isBlank()) {
            throw new ExceptionComptable("Le motif d'une contre-passation est obligatoire");
        }
        List<LigneEcriture> lignes = jdbc.sql("""
                        SELECT compte, sens, montant FROM ecriture_journal WHERE piece_id = :piece ORDER BY id
                        """)
                .param("piece", pieceId)
                .query((rs, i) -> new LigneEcriture(rs.getString("compte"), Sens.depuisCode(rs.getString("sens")),
                        rs.getLong("montant")))
                .list();
        if (lignes.isEmpty()) {
            throw new RessourceIntrouvableException("Pièce comptable", pieceId);
        }
        List<LigneEcriture> inverses = lignes.stream()
                .map(l -> new LigneEcriture(l.compte(), l.sens().inverse(), l.montant()))
                .toList();
        return enregistrer(new PieceComptable(CONTRE_PASSATION, pieceId.toString(), motif, par, inverses));
    }

    @Override
    @Transactional(readOnly = true)
    public long solde(String compte) {
        return jdbc.sql("""
                        SELECT COALESCE(SUM(CASE sens WHEN 'D' THEN montant ELSE -montant END), 0)
                          FROM ecriture_journal WHERE compte = :compte
                        """)
                .param("compte", compte)
                .query(Long.class).single();
    }

    @Override
    @Transactional(readOnly = true)
    public long encoursChauffeur(UUID chauffeurId) {
        return jdbc.sql("SELECT encours FROM solde_chauffeur WHERE chauffeur_id = :id")
                .param("id", chauffeurId)
                .query(Long.class).optional().orElse(0L);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public SoldeChauffeur verrouillerSolde(UUID chauffeurId) {
        jdbc.sql("INSERT INTO solde_chauffeur (chauffeur_id) VALUES (:id) ON CONFLICT (chauffeur_id) DO NOTHING")
                .param("id", chauffeurId).update();
        return jdbc.sql("SELECT encours, en_attente FROM solde_chauffeur WHERE chauffeur_id = :id FOR UPDATE")
                .param("id", chauffeurId)
                .query((rs, i) -> new SoldeChauffeur(chauffeurId, rs.getLong("encours"), rs.getLong("en_attente")))
                .single();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void ajusterEnAttente(UUID chauffeurId, long delta) {
        int lignes = jdbc.sql("""
                        UPDATE solde_chauffeur SET en_attente = en_attente + :delta, maj_le = now()
                         WHERE chauffeur_id = :id
                        """)
                .param("id", chauffeurId).param("delta", delta).update();
        if (lignes == 0) {
            if (delta < 0) {
                throw new ExceptionComptable("Aucune demande en attente pour le chauffeur " + chauffeurId);
            }
            jdbc.sql("INSERT INTO solde_chauffeur (chauffeur_id, en_attente) VALUES (:id, :delta)")
                    .param("id", chauffeurId).param("delta", delta).update();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<EcartSolde> controlerProjection() {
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

    /** Agrège les mouvements par chauffeur puis met à jour la projection (ordre stable pour éviter les interblocages). */
    private void mettreAJourProjection(List<LigneEcriture> lignes) {
        Map<UUID, Long> deltas = new TreeMap<>();
        for (LigneEcriture ligne : lignes) {
            Comptes.chauffeurDeCreance(ligne.compte()).ifPresent(chauffeur -> deltas.merge(chauffeur,
                    ligne.sens() == Sens.DEBIT ? ligne.montant() : -ligne.montant(), Long::sum));
        }
        deltas.forEach((chauffeur, delta) -> jdbc.sql("""
                        INSERT INTO solde_chauffeur (chauffeur_id, encours, maj_le) VALUES (:id, :delta, now())
                        ON CONFLICT (chauffeur_id) DO UPDATE
                           SET encours = solde_chauffeur.encours + EXCLUDED.encours, maj_le = now()
                        """)
                .param("id", chauffeur)
                .param("delta", delta)
                .update());
    }
}
