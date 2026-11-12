package ci.tmk.partenaire.application.domain.yango;

import java.util.Objects;

/**
 * Écriture sur le solde d'un chauffeur (transaction v3).
 *
 * @param montant       positif = crédit (recharge, bonus), négatif = débit (retenue) ; jamais nul
 * @param soldeMinimum  {@code condition.balance_min} : solde minimal exigé avant exécution (retenue sûre)
 * @param parrainage    renseigné uniquement pour {@link NatureTransaction#REFERAL}
 */
public record EcritureSoldeYango(
        String yangoDriverId,
        long montant,
        NatureTransaction nature,
        String description,
        Long soldeMinimum,
        Parrainage parrainage) {

    public EcritureSoldeYango {
        Objects.requireNonNull(yangoDriverId, "yangoDriverId");
        Objects.requireNonNull(nature, "nature");
        if (montant == 0) {
            throw new IllegalArgumentException("Le montant d'une transaction Yango ne peut pas être nul");
        }
        if (nature == NatureTransaction.REFERAL && parrainage == null) {
            throw new IllegalArgumentException("Une transaction de parrainage exige parent et filleul");
        }
    }

    public static EcritureSoldeYango recharge(String yangoDriverId, long montant, String description) {
        exigerPositif(montant);
        return new EcritureSoldeYango(yangoDriverId, montant, NatureTransaction.TOPUP, description, null, null);
    }

    /** Retenue protégée : Yango refuse si le solde est inférieur à {@code montant + plancher}. */
    public static EcritureSoldeYango retenue(String yangoDriverId, long montant, long plancher, String description) {
        exigerPositif(montant);
        return new EcritureSoldeYango(yangoDriverId, -montant, NatureTransaction.OTHER, description,
                montant + plancher, null);
    }

    public static EcritureSoldeYango bonus(String yangoDriverId, long montant, String description) {
        exigerPositif(montant);
        return new EcritureSoldeYango(yangoDriverId, montant, NatureTransaction.BONUS, description, null, null);
    }

    private static void exigerPositif(long montant) {
        if (montant <= 0) {
            throw new IllegalArgumentException("Montant strictement positif attendu : " + montant);
        }
    }

    public record Parrainage(String parentDriverId, String childDriverId, Integer nombreCommandesRequis) {
    }
}
