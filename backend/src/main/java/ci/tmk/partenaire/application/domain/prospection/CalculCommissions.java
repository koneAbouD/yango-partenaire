package ci.tmk.partenaire.application.domain.prospection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Calcul pur des commissions d'un prospecteur pour un mois (section 6) :
 * <ul>
 *   <li>prime d'activation et de rétention, une seule fois par chauffeur, le mois où le seuil est atteint ;</li>
 *   <li>bonus de palier : majoration des primes du mois selon le nombre d'activations du mois ;</li>
 *   <li>commission récurrente sur la marge réelle des {@code moisRecurrents} mois suivant la création du profil,
 *       pondérée par le coefficient qualité ;</li>
 *   <li>reprise (montant négatif) des commissions versées pour un chauffeur déclaré frauduleux.</li>
 * </ul>
 */
public final class CalculCommissions {

    private CalculCommissions() {
    }

    public static List<LigneCommission> calculer(BaremeProspection bareme, YearMonth mois,
                                                 List<SuiviChauffeurApporte> chauffeurs,
                                                 List<CommissionAReprendre> aReprendre) {
        return calculer(Map.of(bareme.version(), bareme), bareme, mois, chauffeurs, aReprendre);
    }

    /**
     * Chaque chauffeur est calculé avec le barème de sa date d'inscription ({@code baremeVersion}) ; le bonus de
     * palier, qui porte sur l'ensemble du mois, utilise le barème en vigueur en fin de mois.
     */
    public static List<LigneCommission> calculer(Map<Integer, BaremeProspection> baremes, BaremeProspection baremeDuMois,
                                                 YearMonth mois, List<SuiviChauffeurApporte> chauffeurs,
                                                 List<CommissionAReprendre> aReprendre) {
        List<LigneCommission> lignes = new ArrayList<>();
        LocalDate finDuMois = mois.atEndOfMonth();
        int activations = 0;
        long primes = 0;

        for (SuiviChauffeurApporte c : chauffeurs) {
            BaremeProspection bareme = baremes.getOrDefault(c.baremeVersion(), baremeDuMois);
            if (c.fraude()) {
                continue;
            }
            if (!c.activationDejaPrimee() && atteint(c.activationAtteinteLe(), finDuMois)) {
                lignes.add(new LigneCommission(TypeCommission.ACTIVATION, c.chauffeurId(), bareme.primeActivation(),
                        null, null, "Activation le " + c.activationAtteinteLe(), bareme.version()));
                activations++;
                primes += bareme.primeActivation();
            }
            if (!c.retentionDejaPrimee() && atteint(c.retentionAtteinteLe(), finDuMois)) {
                lignes.add(new LigneCommission(TypeCommission.RETENTION, c.chauffeurId(), bareme.primeRetention(),
                        null, null, "Rétention le " + c.retentionAtteinteLe(), bareme.version()));
                primes += bareme.primeRetention();
            }
        }

        BigDecimal majoration = baremeDuMois.majoration(activations);
        if (primes > 0 && majoration.signum() > 0) {
            lignes.add(new LigneCommission(TypeCommission.BONUS_PALIER, null, arrondir(majoration.multiply(BigDecimal.valueOf(primes))),
                    null, null, activations + " activation(s) : +" + majoration.movePointRight(2).stripTrailingZeros().toPlainString()
                    + " % sur " + primes + " FCFA de primes", baremeDuMois.version()));
        }

        BigDecimal taux = tauxRetard(chauffeurs);
        for (SuiviChauffeurApporte c : chauffeurs) {
            BaremeProspection bareme = baremes.getOrDefault(c.baremeVersion(), baremeDuMois);
            BigDecimal coefficient = bareme.coefficientQualite(taux);
            if (c.fraude() || c.recurrentDejaVerse() || c.margeDuMois() <= 0 || c.activationAtteinteLe() == null
                    || c.activationAtteinteLe().isAfter(finDuMois)) {
                continue;
            }
            long rang = c.moisCreation().until(mois, java.time.temporal.ChronoUnit.MONTHS);
            if (rang < 1 || rang > bareme.moisRecurrents()) {
                continue;
            }
            long montant = arrondir(bareme.tauxRecurrent().multiply(coefficient).multiply(BigDecimal.valueOf(c.margeDuMois())));
            if (montant > 0) {
                lignes.add(new LigneCommission(TypeCommission.RECURRENTE, c.chauffeurId(), montant, mois.toString(), null,
                        "Marge " + c.margeDuMois() + " FCFA × " + bareme.tauxRecurrent() + " × " + coefficient,
                        bareme.version()));
            }
        }

        for (CommissionAReprendre r : aReprendre) {
            lignes.add(new LigneCommission(TypeCommission.REPRISE, r.chauffeurId(), -r.montant(), null, r.commissionId(),
                    "Reprise " + r.type() + " de " + r.mois() + " (chauffeur frauduleux)", baremeDuMois.version()));
        }
        return lignes;
    }

    /** Part des chauffeurs apportés (hors fraude) ayant une échéance en retard. */
    public static BigDecimal tauxRetard(List<SuiviChauffeurApporte> chauffeurs) {
        long total = chauffeurs.stream().filter(c -> !c.fraude()).count();
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        long enRetard = chauffeurs.stream().filter(c -> !c.fraude() && c.enRetard()).count();
        return BigDecimal.valueOf(enRetard).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
    }

    private static boolean atteint(LocalDate date, LocalDate finDuMois) {
        return date != null && !date.isAfter(finDuMois);
    }

    private static long arrondir(BigDecimal montant) {
        return montant.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
