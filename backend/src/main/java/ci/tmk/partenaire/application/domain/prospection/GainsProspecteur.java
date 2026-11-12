package ci.tmk.partenaire.application.domain.prospection;

import java.math.BigDecimal;
import java.util.List;

/**
 * Tableau de bord du prospecteur (section 10) : pipeline, palier du mois en cours, estimation et relevés.
 *
 * @param estimationDuMois commissions du mois en cours si le calcul était fait maintenant
 */
public record GainsProspecteur(long inscrits, long enValidation, long crees, long actives, long retenus,
                               int activationsDuMois, BigDecimal majorationPalier, Integer prochainPalierA,
                               long estimationDuMois, List<Releve> releves, List<Progression> pipeline) {

    /** Où en est un chauffeur inscrit par rapport aux prochaines primes. */
    public record Progression(InscriptionProspect inscription, int coursesFenetreActivation, int seuilActivation,
                              int coursesFenetreRetention, int seuilRetention, boolean active, boolean retenu) {
    }
}
