package ci.tmk.partenaire.comptabilite;

import java.util.List;
import java.util.UUID;

/**
 * Journal en insertion seule. Toute écriture sur un compte {@code 411-<chauffeur>} met à jour la projection
 * {@code solde_chauffeur} dans la même transaction.
 */
public interface JournalComptable {

    /**
     * Enregistre une pièce équilibrée. Doit être appelé dans la transaction de l'opération métier.
     *
     * @return identifiant de la pièce
     * @throws ExceptionComptable si l'opération a déjà été comptabilisée
     */
    UUID enregistrer(PieceComptable piece);

    /** Corrige une pièce par une écriture inverse (le journal n'est jamais modifié). */
    UUID contrePasser(UUID pieceId, String motif, String par);

    /** Solde d'un compte : débits − crédits. */
    long solde(String compte);

    /** Encours d'un chauffeur lu dans la projection (0 s'il n'a jamais eu d'écriture). */
    long encoursChauffeur(UUID chauffeurId);

    /**
     * Verrouille la ligne {@code solde_chauffeur} (créée si besoin) jusqu'à la fin de la transaction appelante :
     * sérialise le calcul du crédit disponible pour un chauffeur (section 4.1).
     */
    SoldeChauffeur verrouillerSolde(UUID chauffeurId);

    /** Ajuste les demandes en attente (avances non encore créditées). Transaction appelante requise. */
    void ajusterEnAttente(UUID chauffeurId, long delta);

    /** Compare la projection à la somme du journal ; une liste vide signifie « cohérent ». */
    List<EcartSolde> controlerProjection();
}
