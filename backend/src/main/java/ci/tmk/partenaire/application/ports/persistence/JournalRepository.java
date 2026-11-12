package ci.tmk.partenaire.application.ports.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.EcartSolde;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.comptabilite.SoldeChauffeur;

/** Journal en insertion seule et projection {@code solde_chauffeur}. */
public interface JournalRepository {

    /** @throws ci.tmk.partenaire.application.exception.ExceptionComptable si l'opération est déjà comptabilisée */
    void insererPiece(UUID pieceId, PieceComptable piece);

    List<LigneEcriture> lignesDePiece(UUID pieceId);

    long solde(String compte);

    void ajusterEncours(UUID chauffeurId, long delta);

    /** Crée la ligne si besoin puis la verrouille ({@code SELECT … FOR UPDATE}). */
    SoldeChauffeur verrouillerSolde(UUID chauffeurId);

    Optional<SoldeChauffeur> lireSolde(UUID chauffeurId);

    /** @return nombre de lignes modifiées (0 si le chauffeur n'a pas de ligne) */
    int ajusterEnAttente(UUID chauffeurId, long delta);

    void creerSoldeEnAttente(UUID chauffeurId, long enAttente);

    List<EcartSolde> ecartsProjection();
}
