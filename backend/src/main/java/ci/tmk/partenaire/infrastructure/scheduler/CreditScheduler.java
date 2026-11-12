package ci.tmk.partenaire.infrastructure.scheduler;

import ci.tmk.partenaire.application.usecases.comptabilite.ControlerProjectionUseCase;
import ci.tmk.partenaire.application.usecases.credit.ExecuterRetenueAutomatiqueUseCase;
import ci.tmk.partenaire.application.usecases.credit.SuivreEcheancesUseCase;
import ci.tmk.partenaire.application.usecases.notification.EnvoyerNotificationsUseCase;
import ci.tmk.partenaire.application.usecases.prospection.CalculerCommissionsUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Jobs du recouvrement, des notifications et du contrôle comptable. */
@Component
class CreditScheduler {

    private final ExecuterRetenueAutomatiqueUseCase retenue;
    private final SuivreEcheancesUseCase suivi;
    private final EnvoyerNotificationsUseCase notifications;
    private final ControlerProjectionUseCase controle;
    private final CalculerCommissionsUseCase commissions;

    CreditScheduler(ExecuterRetenueAutomatiqueUseCase retenue, SuivreEcheancesUseCase suivi,
                    EnvoyerNotificationsUseCase notifications, ControlerProjectionUseCase controle,
                    CalculerCommissionsUseCase commissions) {
        this.retenue = retenue;
        this.suivi = suivi;
        this.notifications = notifications;
        this.controle = controle;
        this.commissions = commissions;
    }

    /** Section 6.7 : le 1er de chaque mois à 03:00, commissions du mois écoulé. */
    @Scheduled(cron = "${prospection.jobs.calcul-cron:0 0 3 1 * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "prospection-calcul-commissions", lockAtMostFor = "PT1H")
    void calculerCommissions() {
        commissions.moisPrecedent();
    }

    @Scheduled(cron = "${credit.jobs.retenue-cron:0 5 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "credit-retenue-automatique", lockAtMostFor = "PT50M")
    void retenueAutomatique() {
        retenue.executerSiPlageHoraire();
    }

    @Scheduled(cron = "${credit.jobs.suivi-cron:0 */15 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "credit-suivi-echeances", lockAtMostFor = "PT14M")
    void suiviEcheances() {
        suivi.executer();
    }

    @Scheduled(fixedDelayString = "${notification.jobs.envoi-intervalle:PT15S}")
    @SchedulerLock(name = "envoi-notifications", lockAtMostFor = "PT5M")
    void envoyerNotifications() {
        notifications.executer();
    }

    @Scheduled(cron = "${comptabilite.jobs.controle-projection-cron:0 0 4 * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "controle-projection-solde", lockAtMostFor = "PT30M")
    void controlerProjection() {
        controle.executer();
    }
}
