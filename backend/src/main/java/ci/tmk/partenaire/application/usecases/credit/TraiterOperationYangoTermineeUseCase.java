package ci.tmk.partenaire.application.usecases.credit;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.credit.RegleCredit;
import ci.tmk.partenaire.application.domain.credit.Retenue;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.ports.persistence.RetenueRepository;
import ci.tmk.partenaire.application.services.EncaissementService;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suite donnée aux opérations Yango terminées. La dette et l'écriture comptable ne naissent qu'au
 * {@code success} de la recharge (section 3.3) ; un {@code fail} libère le crédit réservé et alerte.
 * Idempotent : un événement rejoué sur une avance ou une retenue déjà traitée est ignoré.
 */
public class TraiterOperationYangoTermineeUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(TraiterOperationYangoTermineeUseCase.class);

    private final AvanceRepository avances;
    private final RetenueRepository retenues;
    private final EncaissementService encaissements;
    private final JournalComptableService journal;
    private final PolitiqueCreditService politique;
    private final NotificationService notifications;
    private final Clock horloge;

    public TraiterOperationYangoTermineeUseCase(AvanceRepository avances, RetenueRepository retenues,
                                                EncaissementService encaissements, JournalComptableService journal,
                                                PolitiqueCreditService politique, NotificationService notifications,
                                                Clock horloge) {
        this.avances = avances;
        this.retenues = retenues;
        this.encaissements = encaissements;
        this.journal = journal;
        this.politique = politique;
        this.notifications = notifications;
        this.horloge = horloge;
    }

    @Transactional
    public void executer(OperationYangoTerminee evenement) {
        if (evenement.type() == TypeOperationYango.TOPUP) {
            surRecharge(evenement);
        } else if (evenement.type() == TypeOperationYango.RETENUE) {
            surRetenue(evenement);
        }
    }

    private void surRecharge(OperationYangoTerminee evenement) {
        Avance avance = avances.findByOperationYangoPourMiseAJour(evenement.operationId()).orElse(null);
        if (avance == null || avance.statut() != StatutAvance.RECHARGE_EN_COURS) {
            LOG.debug("Recharge {} déjà traitée ou sans avance", evenement.operationId());
            return;
        }
        if (evenement.succes()) {
            Instant fin = ouvrirDette(avance, evenement.reference());
            politique.notifierChauffeur(avance.chauffeurId(), "RECHARGE_EFFECTUEE",
                    Map.of("montant", avance.montant(), "date", fin), avance.id());
        } else {
            avance.statut().verifierTransition(StatutAvance.ECHEC_RECHARGE);
            avances.mettreAJour(avance.id(), Map.of("statut", StatutAvance.ECHEC_RECHARGE.name(), "motif_echec",
                    evenement.motifEchec() == null ? "Échec Yango" : evenement.motifEchec()));
            journal.ajusterEnAttente(avance.chauffeurId(), -avance.montant());
            notifications.alerter("RECHARGE_ECHEC", Map.of("chauffeur", politique.chauffeur(avance.chauffeurId()).nomComplet(),
                            "montant", avance.montant(), "motif", String.valueOf(evenement.motifEchec())),
                    avance.id().toString(), Roles.GESTIONNAIRE);
        }
    }

    /** EN_COURS : échéancier selon le niveau, écriture 411/512-YANGO, libération de l'« en attente ». */
    private Instant ouvrirDette(Avance avance, String referenceYango) {
        avance.statut().verifierTransition(StatutAvance.EN_COURS);
        ParametresNiveau niveau = politique.niveau(avance.niveau());
        Instant debut = horloge.instant();
        List<RegleCredit.LigneEcheancier> lignes = RegleCredit.echeancier(avance.montant(), niveau.nombreVersements(),
                debut, niveau.delai());
        lignes.forEach(l -> avances.insererEcheance(avance.id(), l.rang(), l.montant(), l.date()));
        Instant fin = lignes.getLast().date();
        avances.mettreAJour(avance.id(), Map.of("statut", StatutAvance.EN_COURS.name(), "debut_le", debut,
                "date_echeance", fin, "reference_yango", referenceYango == null ? "" : referenceYango));
        journal.enregistrer(new PieceComptable("AVANCE", avance.id().toString(), "Recharge Yango " + referenceYango,
                Roles.SYSTEME,
                List.of(LigneEcriture.debit(Comptes.creanceChauffeur(avance.chauffeurId()), avance.montant()),
                        LigneEcriture.credit(Comptes.YANGO, avance.montant()))));
        journal.ajusterEnAttente(avance.chauffeurId(), -avance.montant());
        return fin;
    }

    private void surRetenue(OperationYangoTerminee evenement) {
        Retenue retenue = retenues.findByOperationYangoPourMiseAJour(evenement.operationId()).orElse(null);
        if (retenue == null || !retenue.enCours()) {
            return;
        }
        if (evenement.succes()) {
            retenues.terminer(retenue.id(), "SUCCES", null);
            encaissements.encaisser(retenue.chauffeurId(), retenue.montant(), CanalRemboursement.RETENUE_YANGO,
                    evenement.reference(), Roles.SYSTEME, Comptes.YANGO, retenue.id(), null, true);
            politique.notifierChauffeur(retenue.chauffeurId(), "RETENUE_EFFECTUEE", Map.of("montant", retenue.montant()),
                    retenue.id());
        } else {
            // Typiquement balance_min non atteint : la prochaine passe recalculera avec le solde à jour.
            retenues.terminer(retenue.id(), "ECHEC", evenement.motifEchec());
            LOG.info("Retenue {} refusée par Yango : {}", retenue.id(), evenement.motifEchec());
        }
    }
}
