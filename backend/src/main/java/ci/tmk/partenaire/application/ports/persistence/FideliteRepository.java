package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.CoursesDuJour;
import ci.tmk.partenaire.application.domain.fidelite.EcheancePonctuelle;
import ci.tmk.partenaire.application.domain.fidelite.MetriquesChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.OffreBienvenue;
import ci.tmk.partenaire.application.domain.fidelite.ParrainageEligible;
import ci.tmk.partenaire.application.domain.fidelite.SituationNiveau;

/** Lectures d'activité pour la fidélité, niveaux, parrainage et offre de bienvenue. */
public interface FideliteRepository {

    /**
     * Métriques des chauffeurs actifs (non licenciés) sur [{@code debut}, {@code fin}] ; un seul chauffeur si
     * {@code chauffeurId} est renseigné.
     */
    List<MetriquesChauffeur> metriques(LocalDate debut, LocalDate fin, LocalDate reference, UUID chauffeurId);

    List<CoursesDuJour> coursesDuJour(LocalDate jour);

    List<EcheancePonctuelle> echeancesSoldeesALHeure(LocalDate jour);

    /** Montant remboursé par chauffeur sur la période (base du cashback). */
    Map<UUID, Long> montantsRembourses(LocalDate debut, LocalDate fin);

    List<SituationNiveau> situationsNiveau(LocalDate debut, LocalDate fin);

    /** @return {@code false} si le mois a déjà été classé pour ce chauffeur */
    boolean enregistrerHistorique(UUID chauffeurId, String mois, String ancien, String nouveau, int courses,
                                  boolean retard);

    void changerNiveau(UUID chauffeurId, String niveau);

    void changerRegleTravail(UUID chauffeurId, String workRuleId);

    Optional<UUID> chauffeurParCodeParrainage(String code);

    void definirParrain(UUID filleulId, UUID parrainId);

    int nombreFilleuls(UUID parrainId);

    List<ParrainageEligible> parrainagesEligibles(int coursesRequises, int jours);

    void ouvrirOffreBienvenue(UUID chauffeurId, String workRuleId, Instant debut, Instant fin);

    List<OffreBienvenue> offresEchues(Instant maintenant);

    void marquerRetourOffre(UUID chauffeurId, UUID operationYangoId);

    Optional<OffreBienvenue> offreParOperation(UUID operationYangoId);

    void terminerOffre(UUID chauffeurId);
}
