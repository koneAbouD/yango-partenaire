package ci.tmk.partenaire.application.usecases.fidelite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.fidelite.OffreBienvenue;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.NiveauFideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.OperationYangoRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.OperationYangoService;

/**
 * Offre de bienvenue (section 5.1) : un profil créé avec la règle de travail « bienvenue » la garde N jours,
 * puis repasse automatiquement sur la règle de son niveau (ou la règle standard). Gère aussi la suite de tout
 * changement de règle confirmé par Yango.
 */
public class GererOffreBienvenueUseCase {

    private final FideliteRepository fidelite;
    private final ChauffeurRepository chauffeurs;
    private final NiveauFideliteRepository niveaux;
    private final OperationYangoRepository operationsYango;
    private final OperationYangoService operations;
    private final NotificationService notifications;
    private final ParametresFidelite conf;
    private final ParametresProspection prospection;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public GererOffreBienvenueUseCase(FideliteRepository fidelite, ChauffeurRepository chauffeurs,
                                      NiveauFideliteRepository niveaux, OperationYangoRepository operationsYango,
                                      OperationYangoService operations, NotificationService notifications,
                                      ParametresFidelite conf, ParametresProspection prospection,
                                      ExecuteurTransactionnel transaction, Clock horloge) {
        this.fidelite = fidelite;
        this.chauffeurs = chauffeurs;
        this.niveaux = niveaux;
        this.operationsYango = operationsYango;
        this.operations = operations;
        this.notifications = notifications;
        this.conf = conf;
        this.prospection = prospection;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    /** Après la création d'un profil par une inscription : ouvre l'offre si une règle « bienvenue » est posée. */
    public void surProfilCree(OperationYangoTerminee evenement) {
        String regle = prospection.workRuleBienvenue();
        if (!evenement.succes() || regle == null || regle.isBlank() || evenement.reference() == null) {
            return;
        }
        transaction.executer(() -> {
            var id = chauffeurs.idsParYangoDriverId(List.of(evenement.reference())).get(evenement.reference());
            if (id != null) {
                Instant debut = horloge.instant();
                fidelite.ouvrirOffreBienvenue(id, regle, debut, debut.plus(Duration.ofDays(conf.joursBienvenue())));
                fidelite.changerRegleTravail(id, regle);
            }
        });
    }

    /** Job quotidien : retour à la règle normale des offres échues. @return nombre de retours planifiés */
    public int retournerOffresEchues() {
        int retours = 0;
        for (OffreBienvenue offre : transaction.executer(() -> fidelite.offresEchues(horloge.instant()))) {
            transaction.executer(() -> retourner(offre));
            retours++;
        }
        return retours;
    }

    private void retourner(OffreBienvenue offre) {
        String cible = niveaux.findByCode(offre.niveau()).map(ParametresNiveau::workRuleId)
                .filter(r -> !r.isBlank()).orElse(conf.workRuleStandard());
        if (cible == null || cible.isBlank() || offre.yangoDriverId() == null) {
            fidelite.terminerOffre(offre.chauffeurId());
            notifications.alerter("VERSEMENT_ECHEC", Map.of("chauffeur", offre.chauffeurId(), "montant", 0,
                            "motif", "fin d'offre de bienvenue sans règle de travail cible : à traiter dans le Control room"),
                    offre.chauffeurId().toString(), Roles.GESTIONNAIRE);
            return;
        }
        var operation = operations.planifierChangementRegle(offre.chauffeurId(), offre.yangoDriverId(), cible,
                "bienvenue-" + offre.chauffeurId(), Roles.SYSTEME);
        fidelite.marquerRetourOffre(offre.chauffeurId(), operation);
    }

    /** Changement de règle confirmé : la fiche est mise à jour et l'offre éventuelle se termine. */
    public void surChangementRegle(OperationYangoTerminee evenement) {
        if (evenement.type() != TypeOperationYango.CHANGEMENT_REGLE || !evenement.succes()) {
            return;
        }
        transaction.executer(() -> {
            OperationYango op = operationsYango.findById(evenement.operationId()).orElse(null);
            if (op == null || op.chauffeurId() == null) {
                return;
            }
            fidelite.changerRegleTravail(op.chauffeurId(), operations.lireRegleCible(op));
            fidelite.offreParOperation(op.id()).ifPresent(o -> fidelite.terminerOffre(o.chauffeurId()));
        });
    }
}
