package ci.tmk.partenaire.credit.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.chauffeur.ChauffeurService;
import ci.tmk.partenaire.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.commun.securite.Roles;
import ci.tmk.partenaire.comptabilite.Comptes;
import ci.tmk.partenaire.comptabilite.JournalComptable;
import ci.tmk.partenaire.comptabilite.LigneEcriture;
import ci.tmk.partenaire.comptabilite.PieceComptable;
import ci.tmk.partenaire.credit.Avance;
import ci.tmk.partenaire.credit.CanalRemboursement;
import ci.tmk.partenaire.credit.StatutAvance;
import ci.tmk.partenaire.fidelite.NiveauxFidelite;
import ci.tmk.partenaire.fidelite.ParametresNiveau;
import ci.tmk.partenaire.notification.Notifications;
import ci.tmk.partenaire.yango.OperationYangoTerminee;
import ci.tmk.partenaire.yango.TypeOperationYango;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Suite donnée aux opérations Yango terminées. La dette et l'écriture comptable ne naissent qu'au
 * {@code success} de la recharge (section 3.3) ; un {@code fail} libère le crédit réservé et alerte.
 * Traitement idempotent : un événement rejoué sur une avance déjà traitée est ignoré.
 */
@Component
class ReactionsOperationsYango {

    private static final Logger LOG = LoggerFactory.getLogger(ReactionsOperationsYango.class);

    private final AvanceRepository avances;
    private final RetenueRepository retenues;
    private final Encaissements encaissements;
    private final JournalComptable journal;
    private final NiveauxFidelite niveaux;
    private final ChauffeurService chauffeurs;
    private final CreditServiceImpl credit;
    private final Notifications notifications;
    private final Clock horloge;

    ReactionsOperationsYango(AvanceRepository avances, RetenueRepository retenues, Encaissements encaissements,
                             JournalComptable journal, NiveauxFidelite niveaux, ChauffeurService chauffeurs,
                             CreditServiceImpl credit, Notifications notifications, Clock horloge) {
        this.avances = avances;
        this.retenues = retenues;
        this.encaissements = encaissements;
        this.journal = journal;
        this.niveaux = niveaux;
        this.chauffeurs = chauffeurs;
        this.credit = credit;
        this.notifications = notifications;
        this.horloge = horloge;
    }

    @ApplicationModuleListener
    void surOperationTerminee(OperationYangoTerminee evenement) {
        if (evenement.type() == TypeOperationYango.TOPUP) {
            surRecharge(evenement);
        } else if (evenement.type() == TypeOperationYango.RETENUE) {
            surRetenue(evenement);
        }
    }

    private void surRecharge(OperationYangoTerminee evenement) {
        Avance avance = avances.verrouillerParOperation(evenement.operationId()).orElse(null);
        if (avance == null || avance.statut() != StatutAvance.RECHARGE_EN_COURS) {
            LOG.debug("Recharge {} déjà traitée ou sans avance", evenement.operationId());
            return;
        }
        FicheChauffeur chauffeur = chauffeurs.lire(avance.chauffeurId());
        if (evenement.succes()) {
            ouvrirDette(avance, evenement.reference());
            credit.notifierChauffeur(avance.chauffeurId(), "RECHARGE_EFFECTUEE",
                    Map.of("montant", avance.montant(), "date", lireEcheanceFinale(avance)), avance.id());
        } else {
            avance.statut().verifierTransition(StatutAvance.ECHEC_RECHARGE);
            avances.majChamps(avance.id(), "statut = 'ECHEC_RECHARGE', motif_echec = :motif",
                    Map.of("motif", evenement.motifEchec() == null ? "Échec Yango" : evenement.motifEchec()));
            journal.ajusterEnAttente(avance.chauffeurId(), -avance.montant());
            notifications.alerter("RECHARGE_ECHEC", Map.of("chauffeur", chauffeur.nomComplet(),
                            "montant", avance.montant(), "motif", String.valueOf(evenement.motifEchec())),
                    avance.id().toString(), Roles.GESTIONNAIRE);
        }
    }

    /** EN_COURS : échéancier selon le niveau, écriture 411/512-YANGO, libération de l'« en attente ». */
    private void ouvrirDette(Avance avance, String referenceYango) {
        avance.statut().verifierTransition(StatutAvance.EN_COURS);
        ParametresNiveau niveau = niveaux.parametres(avance.niveau());
        Instant debut = horloge.instant();
        List<RegleCredit.LigneEcheancier> lignes = RegleCredit.echeancier(avance.montant(), niveau.nombreVersements(),
                debut, niveau.delai());
        lignes.forEach(l -> avances.insererEcheance(avance.id(), l.rang(), l.montant(), l.date()));
        avances.majChamps(avance.id(), """
                        statut = 'EN_COURS', debut_le = :debut, date_echeance = :fin, reference_yango = :ref
                        """,
                Map.of("debut", Timestamp.from(debut), "fin", Timestamp.from(lignes.getLast().date()),
                        "ref", referenceYango == null ? "" : referenceYango));
        journal.enregistrer(new PieceComptable("AVANCE", avance.id().toString(), "Recharge Yango " + referenceYango,
                CreditServiceImpl.SYSTEME,
                List.of(LigneEcriture.debit(Comptes.creanceChauffeur(avance.chauffeurId()), avance.montant()),
                        LigneEcriture.credit(Comptes.YANGO, avance.montant()))));
        journal.ajusterEnAttente(avance.chauffeurId(), -avance.montant());
    }

    private Instant lireEcheanceFinale(Avance avance) {
        return avances.parId(avance.id()).map(Avance::dateEcheance).orElse(null);
    }

    private void surRetenue(OperationYangoTerminee evenement) {
        RetenueRepository.Retenue retenue = retenues.verrouillerParOperation(evenement.operationId()).orElse(null);
        if (retenue == null || !"EN_COURS".equals(retenue.statut())) {
            return;
        }
        if (evenement.succes()) {
            retenues.terminer(retenue.id(), "SUCCES", null);
            encaissements.encaisser(retenue.chauffeurId(), retenue.montant(), CanalRemboursement.RETENUE_YANGO,
                    evenement.reference(), CreditServiceImpl.SYSTEME, Comptes.YANGO, retenue.id(), null, true);
            credit.notifierChauffeur(retenue.chauffeurId(), "RETENUE_EFFECTUEE", Map.of("montant", retenue.montant()),
                    retenue.id());
        } else {
            // Typiquement balance_min non atteint : la prochaine passe recalculera avec le solde à jour.
            retenues.terminer(retenue.id(), "ECHEC", evenement.motifEchec());
            LOG.info("Retenue {} refusée par Yango : {}", retenue.id(), evenement.motifEchec());
        }
    }
}
