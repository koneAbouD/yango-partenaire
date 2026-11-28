package ci.tmk.partenaire.application.usecases.fidelite;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.fidelite.ClassementNiveau;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.domain.fidelite.SituationNiveau;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.NiveauFideliteRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.OperationYangoService;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;

/**
 * Classement mensuel des chauffeurs (sections 5.1 et 5.2) : niveau selon les courses du mois écoulé, un cran
 * de moins en cas de retard. Le changement est historisé, notifié, et la règle de travail du niveau est
 * appliquée chez Yango par l'outbox (sauf pendant l'offre de bienvenue). Rejouable : un mois déjà classé
 * n'est pas recalculé.
 */
public class RecalculerNiveauxUseCase {

    private final FideliteRepository fidelite;
    private final NiveauFideliteRepository niveaux;
    private final OperationYangoService operations;
    private final PolitiqueCreditService politique;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public RecalculerNiveauxUseCase(FideliteRepository fidelite, NiveauFideliteRepository niveaux,
                                    OperationYangoService operations, PolitiqueCreditService politique,
                                    ExecuteurTransactionnel transaction, Clock horloge) {
        this.fidelite = fidelite;
        this.niveaux = niveaux;
        this.operations = operations;
        this.politique = politique;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public int moisPrecedent() {
        return executer(YearMonth.now(horloge.withZone(Horaires.FUSEAU_METIER)).minusMonths(1));
    }

    /** @return nombre de chauffeurs dont le niveau a changé */
    public int executer(YearMonth mois) {
        List<ParametresNiveau> grille = transaction.executer(niveaux::findAll);
        List<SituationNiveau> situations = transaction.executer(
                () -> fidelite.situationsNiveau(mois.atDay(1), mois.atEndOfMonth()));
        int changements = 0;
        for (SituationNiveau s : situations) {
            ParametresNiveau nouveau = ClassementNiveau.classer(grille, s.courses(), s.retard());
            boolean change = transaction.executer(() -> classer(s, nouveau, grille, mois));
            if (change) {
                changements++;
            }
        }
        return changements;
    }

    private boolean classer(SituationNiveau s, ParametresNiveau nouveau, List<ParametresNiveau> grille, YearMonth mois) {
        if (!fidelite.enregistrerHistorique(s.chauffeurId(), mois.toString(), s.niveau(), nouveau.code(), s.courses(),
                s.retard())) {
            return false;
        }
        String workRule = nouveau.workRuleId();
        if (workRule != null && !workRule.isBlank() && !workRule.equals(s.workRuleId()) && !s.offreBienvenueActive()
                && s.yangoDriverId() != null) {
            operations.planifierChangementRegle(s.chauffeurId(), s.yangoDriverId(), workRule,
                    "niveau-" + s.chauffeurId() + "-" + mois, Roles.SYSTEME);
        }
        if (nouveau.code().equals(s.niveau())) {
            return false;
        }
        fidelite.changerNiveau(s.chauffeurId(), nouveau.code());
        politique.notifierChauffeur(s.chauffeurId(), "NIVEAU_CHANGE",
                Map.of("niveau", nouveau.libelle(), "motif", motif(s, nouveau, grille)), s.chauffeurId());
        return true;
    }

    private static String motif(SituationNiveau s, ParametresNiveau nouveau, List<ParametresNiveau> grille) {
        ParametresNiveau ancien = grille.stream().filter(n -> n.code().equals(s.niveau())).findFirst().orElse(nouveau);
        if (nouveau.ordre() > ancien.ordre()) {
            return "Bravo, " + s.courses() + " courses le mois dernier : nouveau plafond d'avance "
                    + nouveau.plafondCredit() + " FCFA.";
        }
        return s.retard() ? "Un retard de remboursement le mois dernier vous fait descendre d'un niveau."
                : "Vous avez fait " + s.courses() + " courses le mois dernier.";
    }
}
