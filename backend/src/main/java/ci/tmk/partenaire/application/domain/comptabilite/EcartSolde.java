package ci.tmk.partenaire.application.domain.comptabilite;

import java.util.UUID;

/** Écart entre la projection {@code solde_chauffeur} et la somme du journal. */
public record EcartSolde(UUID chauffeurId, long encoursProjection, long encoursJournal) {
}
