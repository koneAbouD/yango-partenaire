package ci.tmk.partenaire.application.services;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.EcartSolde;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.comptabilite.Sens;
import ci.tmk.partenaire.application.domain.comptabilite.SoldeChauffeur;
import ci.tmk.partenaire.application.exception.ExceptionComptable;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.JournalRepository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Journal comptable immuable en partie double (section 4.5). Toute écriture sur un compte
 * {@code 411-<chauffeur>} met à jour la projection {@code solde_chauffeur} dans la même transaction.
 */
public class JournalComptableService {

    static final String CONTRE_PASSATION = "CONTRE_PASSATION";

    private final JournalRepository journal;

    public JournalComptableService(JournalRepository journal) {
        this.journal = journal;
    }

    /**
     * Enregistre une pièce équilibrée dans la transaction de l'opération métier.
     *
     * @throws ExceptionComptable si l'opération a déjà été comptabilisée
     */
    @Transactional
    public UUID enregistrer(PieceComptable piece) {
        UUID pieceId = UUID.randomUUID();
        journal.insererPiece(pieceId, piece);
        // Ordre stable des chauffeurs pour éviter les interblocages.
        Map<UUID, Long> deltas = new TreeMap<>();
        for (LigneEcriture ligne : piece.lignes()) {
            Comptes.chauffeurDeCreance(ligne.compte()).ifPresent(chauffeur -> deltas.merge(chauffeur,
                    ligne.sens() == Sens.DEBIT ? ligne.montant() : -ligne.montant(), Long::sum));
        }
        deltas.forEach(journal::ajusterEncours);
        return pieceId;
    }

    /** Corrige une pièce par une écriture inverse (le journal n'est jamais modifié). */
    @Transactional
    public UUID contrePasser(UUID pieceId, String motif, String par) {
        if (motif == null || motif.isBlank()) {
            throw new ExceptionComptable("Le motif d'une contre-passation est obligatoire");
        }
        List<LigneEcriture> lignes = journal.lignesDePiece(pieceId);
        if (lignes.isEmpty()) {
            throw new RessourceIntrouvableException("Pièce comptable", pieceId);
        }
        List<LigneEcriture> inverses = lignes.stream()
                .map(l -> new LigneEcriture(l.compte(), l.sens().inverse(), l.montant()))
                .toList();
        return enregistrer(new PieceComptable(CONTRE_PASSATION, pieceId.toString(), motif, par, inverses));
    }

    /** Solde d'un compte : débits − crédits. */
    @Transactional(readOnly = true)
    public long solde(String compte) {
        return journal.solde(compte);
    }

    /** Encours d'un chauffeur lu dans la projection (0 s'il n'a jamais eu d'écriture). */
    @Transactional(readOnly = true)
    public long encoursChauffeur(UUID chauffeurId) {
        return journal.lireSolde(chauffeurId).map(SoldeChauffeur::encours).orElse(0L);
    }

    /**
     * Verrouille la ligne {@code solde_chauffeur} jusqu'à la fin de la transaction appelante : sérialise le
     * calcul du crédit disponible pour un chauffeur (section 4.1).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public SoldeChauffeur verrouillerSolde(UUID chauffeurId) {
        return journal.verrouillerSolde(chauffeurId);
    }

    /** Ajuste les demandes en attente (avances non encore créditées). Transaction appelante requise. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void ajusterEnAttente(UUID chauffeurId, long delta) {
        if (journal.ajusterEnAttente(chauffeurId, delta) == 0) {
            if (delta < 0) {
                throw new ExceptionComptable("Aucune demande en attente pour le chauffeur " + chauffeurId);
            }
            journal.creerSoldeEnAttente(chauffeurId, delta);
        }
    }

    /** Compare la projection à la somme du journal ; une liste vide signifie « cohérent ». */
    @Transactional(readOnly = true)
    public List<EcartSolde> controlerProjection() {
        return journal.ecartsProjection();
    }
}
