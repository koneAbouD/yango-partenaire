package ci.tmk.partenaire.application.usecases.fidelite;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.fidelite.Gain;
import ci.tmk.partenaire.application.domain.fidelite.MetriquesChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.MoteurRegles;
import ci.tmk.partenaire.application.domain.fidelite.PeriodeEvaluation;
import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.domain.fidelite.TypeRecompense;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.PromotionRepository;
import ci.tmk.partenaire.application.ports.persistence.RecompenseRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.RecompenseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Évaluation quotidienne des règles de promotion (section 5.3) : chaque règle active est évaluée une fois par
 * période terminée de sa récurrence, par priorité décroissante. Chaque attribution est une transaction courte
 * qui consomme le budget de façon atomique : le budget n'est jamais dépassé, même en concurrence (scénario 8).
 */
public class EvaluerPromotionsUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(EvaluerPromotionsUseCase.class);

    private final PromotionRepository promotions;
    private final RecompenseRepository recompenses;
    private final FideliteRepository fidelite;
    private final RecompenseService service;
    private final NotificationService notifications;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public EvaluerPromotionsUseCase(PromotionRepository promotions, RecompenseRepository recompenses,
                                    FideliteRepository fidelite, RecompenseService service,
                                    NotificationService notifications, ExecuteurTransactionnel transaction,
                                    Clock horloge) {
        this.promotions = promotions;
        this.recompenses = recompenses;
        this.fidelite = fidelite;
        this.service = service;
        this.notifications = notifications;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    /** @return nombre de récompenses attribuées */
    public int executer() {
        LocalDate aujourdhui = LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER));
        List<RegleCampagne> regles = transaction.executer(promotions::actives).stream()
                .sorted(Comparator.comparingInt(RegleCampagne::priorite).reversed()).toList();
        int total = 0;
        for (RegleCampagne regle : regles) {
            Optional<PeriodeEvaluation> periode = PeriodeEvaluation.derniereTerminee(regle.periode(), aujourdhui);
            if (periode.isEmpty() || transaction.executer(() -> promotions.dejaEvaluee(regle.id(), periode.get().cle()))) {
                continue;
            }
            total += evaluer(regle, periode.get(), aujourdhui);
        }
        return total;
    }

    /** Évalue une règle sur une période et enregistre l'évaluation (rejouable : les doublons sont ignorés). */
    public int evaluer(RegleCampagne regle, PeriodeEvaluation periode, LocalDate aujourdhui) {
        List<MetriquesChauffeur> mesures = transaction.executer(
                () -> fidelite.metriques(periode.debut(), periode.fin(), aujourdhui, null));
        int attribuees = 0;
        int enAttente = 0;
        boolean budgetEpuise = false;
        for (MetriquesChauffeur m : mesures) {
            Optional<Gain> gain = MoteurRegles.evaluer(regle, m);
            if (gain.isEmpty()) {
                continue;
            }
            Recompense r = transaction.executer(() -> attribuer(regle, periode, m.chauffeurId(), gain.get()));
            if (r == null) {
                budgetEpuise |= regle.budgetMax() != null && gain.get().montant() > 0;
                continue;
            }
            attribuees++;
            if (r.statut() == StatutRecompense.EN_ATTENTE) {
                enAttente++;
            }
        }
        int nombre = attribuees;
        int aValider = enAttente;
        boolean epuise = budgetEpuise;
        transaction.executer(() -> {
            promotions.enregistrerEvaluation(regle.id(), periode.cle(), nombre);
            if (aValider > 0) {
                notifications.alerter("RECOMPENSE_A_VALIDER", Map.of("motif", aValider + " récompense(s) de la "
                        + "promotion « " + regle.libelle() + " » à valider"), regle.id().toString(), Roles.GESTIONNAIRE);
            }
            if (epuise) {
                notifications.alerter("RECOMPENSE_A_VALIDER", Map.of("motif", "Budget de la promotion « "
                        + regle.libelle() + " » épuisé"), regle.id().toString(), Roles.ADMIN);
            }
        });
        LOG.info("Promotion {} période {} : {} récompense(s)", regle.code(), periode.cle(), nombre);
        return nombre;
    }

    /** Une attribution : exclusivité des promotions non cumulables, puis budget et insertion atomiques. */
    public Recompense attribuer(RegleCampagne regle, PeriodeEvaluation periode, UUID chauffeurId, Gain gain) {
        if (recompenses.promotionExclusive(chauffeurId, periode.debut(), periode.fin(), !regle.cumulable())) {
            return null;
        }
        return service.attribuer(new Recompense(UUID.randomUUID(), chauffeurId, regle.id(), TypeRecompense.PROMOTION,
                periode.cle(), periode.debut(), periode.fin(), gain.montant(), gain.points(), regle.cumulable(), null,
                null, regle.libelle(), null, null, null, null, null));
    }
}
