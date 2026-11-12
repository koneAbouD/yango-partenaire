package ci.tmk.partenaire.application.domain.credit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Vue « situation » (section 9) : encours, plafond, crédit disponible, niveau, prochaine échéance, solde Yango.
 *
 * @param motifsBlocage vide si une nouvelle avance est possible
 */
public record SituationChauffeur(
        UUID chauffeurId,
        String nom,
        String niveau,
        long plafond,
        long encours,
        long enAttente,
        long creditDisponible,
        Instant prochaineEcheance,
        long montantProchaineEcheance,
        boolean retenueAutomatiqueActive,
        Long soldeYango,
        long points,
        List<String> motifsBlocage) {
}
