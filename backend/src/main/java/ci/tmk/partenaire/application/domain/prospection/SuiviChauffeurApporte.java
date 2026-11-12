package ci.tmk.partenaire.application.domain.prospection;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Ce qu'il faut savoir d'un chauffeur apporté pour calculer les commissions d'un mois (issu de
 * {@code activite_journaliere} et des commissions déjà attribuées).
 *
 * @param activationAtteinteLe jour où le seuil d'activation a été atteint dans le délai, sinon {@code null}
 * @param retentionAtteinteLe  jour où le seuil de rétention a été atteint dans le délai, sinon {@code null}
 * @param margeDuMois          marge partenaire réelle du chauffeur sur le mois calculé
 * @param recurrentDejaVerse   une commission récurrente existe déjà pour ce mois
 * @param enRetard             le chauffeur a une échéance en retard (coefficient qualité)
 * @param baremeVersion        barème en vigueur à la date d'inscription
 */
public record SuiviChauffeurApporte(UUID chauffeurId, YearMonth moisCreation, LocalDate activationAtteinteLe,
                                    LocalDate retentionAtteinteLe, boolean activationDejaPrimee,
                                    boolean retentionDejaPrimee, long margeDuMois, boolean recurrentDejaVerse,
                                    boolean enRetard, boolean fraude, int baremeVersion) {

    /**
     * Construit le suivi à partir des courses terminées jour par jour depuis la création du profil : un seuil est
     * atteint le jour où le cumul des courses du délai (jour de création inclus) l'atteint.
     */
    public static SuiviChauffeurApporte depuis(ChauffeurApporte c, BaremeProspection bareme) {
        return new SuiviChauffeurApporte(c.chauffeurId(), YearMonth.from(c.profilCreeLe()),
                dateAtteinte(c, bareme.delaiActivationJours(), bareme.seuilActivationCourses()),
                dateAtteinte(c, bareme.delaiRetentionJours(), bareme.seuilRetentionCourses()),
                c.activationDejaPrimee(), c.retentionDejaPrimee(), c.margeDuMois(), c.recurrentDejaVerse(),
                c.enRetard(), c.fraude(), bareme.version());
    }

    static LocalDate dateAtteinte(ChauffeurApporte c, int delaiJours, int seuil) {
        int cumul = 0;
        for (int jour = 0; jour < delaiJours; jour++) {
            LocalDate date = c.profilCreeLe().plusDays(jour);
            cumul += c.coursesParJour().getOrDefault(date, 0);
            if (cumul >= seuil) {
                return date;
            }
        }
        return null;
    }
}
