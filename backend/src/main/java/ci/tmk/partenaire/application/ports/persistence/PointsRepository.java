package ci.tmk.partenaire.application.ports.persistence;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.MouvementPoints;

/** Compte de points de fidélité : mouvements immuables, idempotents par référence. */
public interface PointsRepository {

    /** @return {@code false} si un mouvement de même référence existe déjà */
    boolean enregistrer(UUID chauffeurId, int points, String motif, String ref);

    int solde(UUID chauffeurId);

    /** Solde lu sous verrou de la fiche chauffeur : deux échanges simultanés ne dépensent pas deux fois. */
    int soldeVerrouille(UUID chauffeurId);

    List<MouvementPoints> historique(UUID chauffeurId, int limite);
}
