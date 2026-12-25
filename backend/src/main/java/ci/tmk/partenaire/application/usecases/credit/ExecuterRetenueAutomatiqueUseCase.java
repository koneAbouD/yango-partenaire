package ci.tmk.partenaire.application.usecases.credit;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.credit.CandidatRetenue;
import ci.tmk.partenaire.application.domain.credit.ParametresCredit;
import ci.tmk.partenaire.application.domain.credit.RegleCredit;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.SoldeYango;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.EcheanceRepository;
import ci.tmk.partenaire.application.ports.persistence.RetenueRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.application.services.OperationYangoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Retenue automatique sur le solde Yango (section 4.2), pour les chauffeurs dont la convention l'autorise et
 * qui ont une échéance due. Arrêtée par défaut (ADR 0036) : {@code credit.retenue.active}. Montant = min(dû, solde − bloqué − plancher), protégé par {@code balance_min}.
 */
public class ExecuterRetenueAutomatiqueUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ExecuterRetenueAutomatiqueUseCase.class);

    private final EcheanceRepository echeances;
    private final RetenueRepository retenues;
    private final YangoFleetClient yango;
    private final OperationYangoService operations;
    private final JournalComptableService journal;
    private final ExecuteurTransactionnel transaction;
    private final ParametresCredit.Retenue conf;
    private final Clock horloge;

    public ExecuterRetenueAutomatiqueUseCase(EcheanceRepository echeances, RetenueRepository retenues,
                                             YangoFleetClient yango, OperationYangoService operations,
                                             JournalComptableService journal, ExecuteurTransactionnel transaction,
                                             ParametresCredit conf, Clock horloge) {
        this.echeances = echeances;
        this.retenues = retenues;
        this.yango = yango;
        this.operations = operations;
        this.journal = journal;
        this.transaction = transaction;
        this.conf = conf.retenue();
        this.horloge = horloge;
    }

    /** Passage planifié : ne fait rien hors de la plage horaire autorisée (heure d'Abidjan). */
    public int executerSiPlageHoraire() {
        int heure = ZonedDateTime.ofInstant(horloge.instant(), Horaires.FUSEAU_METIER).getHour();
        return heure < conf.heureDebut() || heure > conf.heureFin() ? 0 : executer();
    }

    /** @return nombre de retenues planifiées ; toujours 0 quand la retenue est arrêtée */
    public int executer() {
        if (!conf.active()) {
            return 0;
        }
        int planifiees = 0;
        for (CandidatRetenue candidat : transaction.executer(
                () -> echeances.candidatsRetenue(horloge.instant().plus(conf.anticipation())))) {
            SoldeYango solde;
            try {
                // Lecture Yango hors transaction SQL.
                solde = yango.lireSolde(candidat.yangoDriverId());
            } catch (YangoApiException e) {
                LOG.warn("Solde Yango illisible pour {} : retenue reportée ({})", candidat.chauffeurId(), e.getMessage());
                continue;
            }
            long montant = RegleCredit.montantRetenue(candidat.du(), solde.solde(), solde.soldeBloque(),
                    conf.plancher(), conf.minimum());
            if (montant > 0 && Boolean.TRUE.equals(transaction.executer(() -> planifier(candidat, montant, solde)))) {
                planifiees++;
            }
        }
        return planifiees;
    }

    private boolean planifier(CandidatRetenue candidat, long montant, SoldeYango solde) {
        journal.verrouillerSolde(candidat.chauffeurId());
        if (retenues.existeEnCours(candidat.chauffeurId())) {
            return false;
        }
        // Le dû a pu baisser depuis la lecture (remboursement en espèces entre-temps).
        long montantFinal = Math.min(montant,
                echeances.duAu(candidat.chauffeurId(), horloge.instant().plus(conf.anticipation())));
        if (montantFinal < conf.minimum()) {
            return false;
        }
        UUID retenueId = UUID.randomUUID();
        UUID operation = operations.planifierEcriture(TypeOperationYango.RETENUE, candidat.chauffeurId(),
                retenueId.toString(),
                EcritureSoldeYango.retenue(candidat.yangoDriverId(), montantFinal, conf.plancher(),
                        "Remboursement avance partenaire"),
                Roles.SYSTEME);
        retenues.inserer(retenueId, candidat.chauffeurId(), montantFinal, solde.solde(), solde.soldeBloque(),
                conf.plancher(), operation);
        return true;
    }
}
