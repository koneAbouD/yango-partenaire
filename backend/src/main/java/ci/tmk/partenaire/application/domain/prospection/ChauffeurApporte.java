package ci.tmk.partenaire.application.domain.prospection;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * Données brutes d'un chauffeur apporté, lues en base pour le calcul d'un mois.
 *
 * @param profilCreeLe   jour (heure d'Abidjan) de création du profil Yango
 * @param coursesParJour courses terminées par jour, à partir de {@code profilCreeLe}
 */
public record ChauffeurApporte(UUID chauffeurId, java.time.Instant inscriptionSoumiseLe, LocalDate profilCreeLe,
                               Map<LocalDate, Integer> coursesParJour, long margeDuMois,
                               boolean activationDejaPrimee, boolean retentionDejaPrimee, boolean recurrentDejaVerse,
                               boolean enRetard, boolean fraude) {
}
