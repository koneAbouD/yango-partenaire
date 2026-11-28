package ci.tmk.partenaire.application.usecases.fidelite;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.domain.fidelite.TypeRecompense;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.RecompenseService;

/** Cashback mensuel (section 5.1) : un pourcentage des remboursements du mois, plafonné. Un seul par mois. */
public class CalculerCashbackUseCase {

    private final FideliteRepository fidelite;
    private final RecompenseService service;
    private final NotificationService notifications;
    private final ParametresFidelite conf;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public CalculerCashbackUseCase(FideliteRepository fidelite, RecompenseService service,
                                   NotificationService notifications, ParametresFidelite conf,
                                   ExecuteurTransactionnel transaction, Clock horloge) {
        this.fidelite = fidelite;
        this.service = service;
        this.notifications = notifications;
        this.conf = conf;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public int moisPrecedent() {
        return executer(YearMonth.now(horloge.withZone(Horaires.FUSEAU_METIER)).minusMonths(1));
    }

    public static long montant(long rembourse, BigDecimal taux, long plafond) {
        long brut = BigDecimal.valueOf(rembourse).multiply(taux).setScale(0, RoundingMode.DOWN).longValue();
        return Math.min(brut, plafond);
    }

    /** @return nombre de cashbacks attribués */
    public int executer(YearMonth mois) {
        if (conf.tauxCashback().signum() <= 0) {
            return 0;
        }
        Map<UUID, Long> rembourses = transaction.executer(
                () -> fidelite.montantsRembourses(mois.atDay(1), mois.atEndOfMonth()));
        int attribues = 0;
        int enAttente = 0;
        for (var entree : rembourses.entrySet()) {
            long m = montant(entree.getValue(), conf.tauxCashback(), conf.plafondCashbackMensuel());
            if (m <= 0) {
                continue;
            }
            Recompense r = transaction.executer(() -> service.attribuer(new Recompense(UUID.randomUUID(),
                    entree.getKey(), null, TypeRecompense.CASHBACK, mois.toString(), mois.atDay(1), mois.atEndOfMonth(),
                    m, 0, true, null, null, "Cashback " + mois, null, null, null, null, null)));
            if (r != null) {
                attribues++;
                enAttente += r.statut() == StatutRecompense.EN_ATTENTE ? 1 : 0;
            }
        }
        if (enAttente > 0) {
            int n = enAttente;
            transaction.executer(() -> notifications.alerter("RECOMPENSE_A_VALIDER",
                    Map.of("motif", n + " cashback(s) de " + mois + " à valider"), "cashback-" + mois,
                    Roles.GESTIONNAIRE));
        }
        return attribues;
    }
}
