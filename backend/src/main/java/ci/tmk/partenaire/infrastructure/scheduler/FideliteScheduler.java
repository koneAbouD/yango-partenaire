package ci.tmk.partenaire.infrastructure.scheduler;

import ci.tmk.partenaire.application.usecases.fidelite.CalculerCashbackUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.CrediterPointsUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.EvaluerPromotionsUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererOffreBienvenueUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererParrainageUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.RecalculerNiveauxUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Jobs de la fidélisation (section 5), après la synchronisation nocturne de l'activité. */
@Component
class FideliteScheduler {

    private final RecalculerNiveauxUseCase niveaux;
    private final CalculerCashbackUseCase cashback;
    private final EvaluerPromotionsUseCase promotions;
    private final CrediterPointsUseCase points;
    private final GererParrainageUseCase parrainage;
    private final GererOffreBienvenueUseCase bienvenue;

    FideliteScheduler(RecalculerNiveauxUseCase niveaux, CalculerCashbackUseCase cashback,
                      EvaluerPromotionsUseCase promotions, CrediterPointsUseCase points,
                      GererParrainageUseCase parrainage, GererOffreBienvenueUseCase bienvenue) {
        this.niveaux = niveaux;
        this.cashback = cashback;
        this.promotions = promotions;
        this.points = points;
        this.parrainage = parrainage;
        this.bienvenue = bienvenue;
    }

    @Scheduled(cron = "${fidelite.jobs.niveaux-cron:0 0 2 1 * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "fidelite-niveaux", lockAtMostFor = "PT1H")
    void recalculerNiveaux() {
        niveaux.moisPrecedent();
    }

    @Scheduled(cron = "${fidelite.jobs.cashback-cron:0 30 3 1 * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "fidelite-cashback", lockAtMostFor = "PT1H")
    void calculerCashback() {
        cashback.moisPrecedent();
    }

    @Scheduled(cron = "${fidelite.jobs.points-cron:0 30 4 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "fidelite-points", lockAtMostFor = "PT30M")
    void crediterPoints() {
        points.jourPrecedent();
    }

    @Scheduled(cron = "${fidelite.jobs.promotions-cron:0 0 5 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "fidelite-promotions", lockAtMostFor = "PT1H")
    void evaluerPromotions() {
        promotions.executer();
    }

    @Scheduled(cron = "${fidelite.jobs.parrainage-cron:0 15 5 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "fidelite-parrainage", lockAtMostFor = "PT30M")
    void detecterParrainages() {
        parrainage.detecter();
    }

    @Scheduled(cron = "${fidelite.jobs.bienvenue-cron:0 0 6 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "fidelite-bienvenue", lockAtMostFor = "PT30M")
    void retourOffresBienvenue() {
        bienvenue.retournerOffresEchues();
    }
}
