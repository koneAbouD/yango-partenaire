package ci.tmk.partenaire.application.services;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.credit.Echeance;
import ci.tmk.partenaire.application.domain.credit.RegleCredit;
import ci.tmk.partenaire.application.domain.credit.Remboursement;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.domain.credit.StatutEcheance;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.ports.persistence.EcheanceRepository;
import ci.tmk.partenaire.application.ports.persistence.RemboursementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enregistrement d'un remboursement, quel que soit son canal : imputation FIFO, mise à jour des échéances et
 * des avances, écriture comptable (débit du compte d'encaissement, crédit de la créance 411).
 */
public class EncaissementService {

    private static final Logger LOG = LoggerFactory.getLogger(EncaissementService.class);

    private final AvanceRepository avances;
    private final EcheanceRepository echeances;
    private final RemboursementRepository remboursements;
    private final JournalComptableService journal;
    private final NotificationService notifications;

    public EncaissementService(AvanceRepository avances, EcheanceRepository echeances,
                               RemboursementRepository remboursements, JournalComptableService journal,
                               NotificationService notifications) {
        this.avances = avances;
        this.echeances = echeances;
        this.remboursements = remboursements;
        this.journal = journal;
        this.notifications = notifications;
    }

    /**
     * @param compteDebit      compte qui reçoit l'argent (caisse du gestionnaire, mobile money, 512-YANGO)
     * @param accepterExcedent {@code true} pour une retenue déjà prélevée chez Yango : l'excédent éventuel reste
     *                         en avoir (encours négatif) et une alerte est émise ; {@code false} : refus
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Remboursement encaisser(UUID chauffeurId, long montant, CanalRemboursement canal, String reference,
                                   String par, String compteDebit, UUID retenueId, String cleIdempotence,
                                   boolean accepterExcedent) {
        if (montant <= 0) {
            throw new ExceptionMetier("MONTANT_INVALIDE", "Le montant doit être strictement positif");
        }
        // Sérialise avec les demandes d'avance et les autres encaissements du même chauffeur.
        journal.verrouillerSolde(chauffeurId);

        List<Echeance> ouvertes = echeances.ouvertesFifoPourMiseAJour(chauffeurId);
        long du = ouvertes.stream().mapToLong(Echeance::restant).sum();
        if (montant > du && !accepterExcedent) {
            throw new ExceptionMetier("TROP_PERCU",
                    "Le montant (" + montant + " FCFA) dépasse la dette restante (" + du + " FCFA)");
        }

        UUID id = UUID.randomUUID();
        remboursements.inserer(id, chauffeurId, montant, canal, reference, par, retenueId, cleIdempotence);

        List<RegleCredit.Affectation> affectations = RegleCredit.imputerFifo(montant, ouvertes.stream()
                .map(e -> new RegleCredit.EcheanceOuverte(e.id(), e.restant())).toList());
        Set<UUID> avancesTouchees = new LinkedHashSet<>();
        for (RegleCredit.Affectation a : affectations) {
            echeances.imputer(id, a.echeanceId(), a.montant());
            ouvertes.stream().filter(e -> e.id().equals(a.echeanceId())).findFirst()
                    .ifPresent(e -> avancesTouchees.add(e.avanceId()));
        }
        avancesTouchees.forEach(this::recalculerStatut);

        journal.enregistrer(new PieceComptable("REMBOURSEMENT", id.toString(), "Remboursement " + canal, par,
                List.of(LigneEcriture.debit(compteDebit, montant),
                        LigneEcriture.credit(Comptes.creanceChauffeur(chauffeurId), montant))));

        if (montant > du) {
            LOG.warn("Encaissement {} de {} FCFA supérieur à la dette ({}) : avoir de {} FCFA", id, montant, du,
                    montant - du);
            notifications.alerter("AVOIR_CHAUFFEUR", Map.of("motif", "Avoir de " + (montant - du)
                    + " FCFA pour le chauffeur " + chauffeurId + " après " + canal), id.toString(), Roles.GESTIONNAIRE);
        }
        return remboursements.findById(id).orElseThrow();
    }

    /** Statut de l'avance déduit de ses échéances après un encaissement. */
    private void recalculerStatut(UUID avanceId) {
        Avance avance = avances.findByIdPourMiseAJour(avanceId).orElseThrow();
        List<Echeance> liste = avance.echeances();
        boolean toutesSoldees = liste.stream()
                .allMatch(e -> e.statut() == StatutEcheance.SOLDEE || e.statut() == StatutEcheance.ANNULEE);
        boolean retard = liste.stream().anyMatch(e -> e.statut() == StatutEcheance.EN_RETARD);

        StatutAvance cible;
        if (toutesSoldees) {
            cible = StatutAvance.SOLDEE;
        } else if (avance.statut() == StatutAvance.CONTENTIEUX) {
            cible = StatutAvance.CONTENTIEUX;
        } else if (retard) {
            cible = StatutAvance.EN_RETARD;
        } else {
            cible = StatutAvance.PARTIELLEMENT_REMBOURSEE;
        }
        if (cible != avance.statut()) {
            avance.statut().verifierTransition(cible);
            avances.changerStatut(avanceId, cible);
        }
    }
}
