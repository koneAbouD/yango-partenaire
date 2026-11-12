package ci.tmk.partenaire.application.domain.prospection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Barème versionné (section 6.3 et 6.4). Une commission est toujours calculée avec le barème en vigueur à la
 * date d'inscription du chauffeur.
 */
public record BaremeProspection(int version, Instant actifDepuis, long primeActivation, int seuilActivationCourses,
                                int delaiActivationJours, long primeRetention, int seuilRetentionCourses,
                                int delaiRetentionJours, BigDecimal tauxRecurrent, int moisRecurrents,
                                List<Palier> paliers, List<CoefficientQualite> coefficientsQualite,
                                int delaiReactivationJours) {

    /** @param max {@code null} = sans borne haute ; @param majoration part ajoutée aux primes du mois */
    public record Palier(int min, Integer max, BigDecimal majoration) {
    }

    /** @param retardMax {@code null} = sans borne ; @param inclusif la borne appartient à la tranche */
    public record CoefficientQualite(BigDecimal retardMax, boolean inclusif, BigDecimal coefficient) {
    }

    /** Majoration des primes selon le nombre de chauffeurs activés dans le mois. */
    public BigDecimal majoration(int activationsDuMois) {
        return paliers.stream()
                .filter(p -> activationsDuMois >= p.min() && (p.max() == null || activationsDuMois <= p.max()))
                .map(Palier::majoration)
                .findFirst().orElse(BigDecimal.ZERO);
    }

    /** Coefficient appliqué à la commission récurrente selon la part de chauffeurs apportés en retard. */
    public BigDecimal coefficientQualite(BigDecimal tauxRetard) {
        for (CoefficientQualite tranche : coefficientsQualite) {
            if (tranche.retardMax() == null) {
                return tranche.coefficient();
            }
            int comparaison = tauxRetard.compareTo(tranche.retardMax());
            if (comparaison < 0 || (tranche.inclusif() && comparaison == 0)) {
                return tranche.coefficient();
            }
        }
        return BigDecimal.ONE;
    }
}
