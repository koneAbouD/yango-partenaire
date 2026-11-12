package ci.tmk.partenaire.application.domain.comptabilite;

import java.util.UUID;

/**
 * @param encours   dette comptabilisée (compte 411)
 * @param enAttente avances demandées ou validées dont la recharge n'est pas encore confirmée
 */
public record SoldeChauffeur(UUID chauffeurId, long encours, long enAttente) {
}
