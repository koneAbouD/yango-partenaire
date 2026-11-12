package ci.tmk.partenaire.application.domain.fidelite;

import java.time.LocalDate;
import java.util.UUID;

/** Filleul ayant atteint l'objectif de courses dans ses premiers jours (section 5.1, parrainage). */
public record ParrainageEligible(UUID parrainId, String parrainYangoId, UUID filleulId, String filleulYangoId,
                                 String filleulNom, LocalDate inscritLe, int courses) {
}
