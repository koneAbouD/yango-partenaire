package ci.tmk.partenaire.application.services;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.domain.fidelite.TypeRecompense;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.NatureTransaction;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.PointsRepository;
import ci.tmk.partenaire.application.ports.persistence.PromotionRepository;
import ci.tmk.partenaire.application.ports.persistence.RecompenseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cycle de vie d'une récompense (section 5) : attribution sous budget, validation au-delà du seuil, versement
 * sur le solde Yango par l'outbox (BONUS ou REFERAL), écriture 623-PROMOTIONS / 512-YANGO au {@code success}
 * seulement. Les points sont crédités immédiatement. Méthodes appelées dans la transaction de l'appelant.
 */
public class RecompenseService {

    private static final Logger LOG = LoggerFactory.getLogger(RecompenseService.class);

    private final RecompenseRepository recompenses;
    private final PromotionRepository promotions;
    private final PointsRepository points;
    private final ChauffeurRepository chauffeurs;
    private final OperationYangoService operations;
    private final JournalComptableService journal;
    private final NotificationService notifications;
    private final PolitiqueCreditService politique;
    private final ParametresFidelite conf;
    private final Clock horloge;

    public RecompenseService(RecompenseRepository recompenses, PromotionRepository promotions, PointsRepository points,
                             ChauffeurRepository chauffeurs, OperationYangoService operations,
                             JournalComptableService journal, NotificationService notifications,
                             PolitiqueCreditService politique, ParametresFidelite conf, Clock horloge) {
        this.recompenses = recompenses;
        this.promotions = promotions;
        this.points = points;
        this.chauffeurs = chauffeurs;
        this.operations = operations;
        this.journal = journal;
        this.notifications = notifications;
        this.politique = politique;
        this.conf = conf;
        this.horloge = horloge;
    }

    /**
     * Attribue une récompense : le montant est d'abord prélevé sur le budget de la règle (instruction atomique),
     * puis la récompense est insérée si elle n'existe pas déjà. Le statut initial est {@code VALIDEE} sous le
     * seuil de versement automatique, {@code EN_ATTENTE} au-delà ; une récompense en points seuls est
     * immédiatement {@code VERSEE}.
     *
     * @return la récompense créée, ou {@code null} si budget épuisé ou déjà attribuée
     */
    public Recompense attribuer(Recompense candidate) {
        if (candidate.regleId() != null && candidate.montant() > 0
                && !promotions.consommerBudget(candidate.regleId(), candidate.montant())) {
            return null;
        }
        Recompense recompense = avecStatut(candidate, statutInitial(candidate));
        if (!recompenses.inserer(recompense)) {
            if (candidate.regleId() != null && candidate.montant() > 0) {
                promotions.libererBudget(candidate.regleId(), candidate.montant());
            }
            return null;
        }
        if (recompense.points() > 0) {
            points.enregistrer(recompense.chauffeurId(), recompense.points(), libelle(recompense),
                    "recompense-" + recompense.id());
        }
        if (recompense.statut() == StatutRecompense.VALIDEE) {
            planifierVersement(recompense);
        }
        return recompense;
    }

    private StatutRecompense statutInitial(Recompense r) {
        if (r.statut() != null) {
            return r.statut();
        }
        if (r.montant() == 0) {
            return StatutRecompense.VERSEE;
        }
        return r.montant() <= conf.seuilVersementAuto() ? StatutRecompense.VALIDEE : StatutRecompense.EN_ATTENTE;
    }

    /** Planifie le versement Yango d'une récompense validée ; sans profil Yango, la récompense passe en échec. */
    public void planifierVersement(Recompense r) {
        FicheChauffeur beneficiaire = politique.chauffeur(r.chauffeurId());
        if (beneficiaire.yangoDriverId() == null) {
            recompenses.changerStatut(r.id(), StatutRecompense.ECHEC, null, "Chauffeur sans profil Yango");
            liberer(r);
            return;
        }
        String description = tronquer(libelle(r));
        EcritureSoldeYango ecriture;
        TypeOperationYango type;
        if (r.type() == TypeRecompense.PARRAINAGE && r.filleulId() != null) {
            String filleul = chauffeurs.findById(r.filleulId()).map(FicheChauffeur::yangoDriverId).orElse(null);
            if (filleul == null) {
                recompenses.changerStatut(r.id(), StatutRecompense.ECHEC, null, "Filleul sans profil Yango");
                return;
            }
            ecriture = new EcritureSoldeYango(beneficiaire.yangoDriverId(), r.montant(), NatureTransaction.REFERAL,
                    description, null, new EcritureSoldeYango.Parrainage(beneficiaire.yangoDriverId(), filleul, null));
            type = TypeOperationYango.REFERAL;
        } else {
            ecriture = EcritureSoldeYango.bonus(beneficiaire.yangoDriverId(), r.montant(), description);
            type = TypeOperationYango.BONUS;
        }
        UUID operation = operations.planifierEcriture(type, r.chauffeurId(), "recompense-" + r.id(), ecriture,
                Roles.SYSTEME);
        recompenses.marquerVersementEnCours(r.id(), operation);
    }

    /**
     * Suite du versement : au succès, la récompense est versée et comptabilisée ; à l'échec, le budget est
     * rendu (et les points d'un échange recrédités). Une opération relancée après échec peut encore réussir.
     */
    public void surVersementTermine(OperationYangoTerminee evenement) {
        Recompense r = recompenses.findByOperationYangoPourMiseAJour(evenement.operationId()).orElse(null);
        if (r == null || (r.statut() != StatutRecompense.VERSEMENT_EN_COURS && r.statut() != StatutRecompense.ECHEC)) {
            return;
        }
        if (evenement.succes()) {
            if (r.statut() == StatutRecompense.ECHEC) {
                reprendre(r);
            }
            recompenses.marquerVersee(r.id(), horloge.instant());
            journal.enregistrer(new PieceComptable("RECOMPENSE", r.id().toString(),
                    libelle(r) + " (Yango " + evenement.reference() + ")", Roles.SYSTEME,
                    List.of(LigneEcriture.debit(Comptes.PROMOTIONS, r.montant()),
                            LigneEcriture.credit(Comptes.YANGO, r.montant()))));
            politique.notifierChauffeur(r.chauffeurId(), "RECOMPENSE_VERSEE",
                    Map.of("montant", r.montant(), "motif", libelle(r)), r.id());
            return;
        }
        if (r.statut() == StatutRecompense.ECHEC) {
            return;
        }
        String motif = evenement.motifEchec() == null ? "Refus Yango" : evenement.motifEchec();
        recompenses.changerStatut(r.id(), StatutRecompense.ECHEC, null, motif);
        liberer(r);
        notifications.alerter("VERSEMENT_ECHEC", Map.of("chauffeur", politique.chauffeur(r.chauffeurId()).nomComplet(),
                "montant", r.montant(), "motif", motif), r.id().toString(), Roles.GESTIONNAIRE);
    }

    /** Rend le budget consommé ; un échange de points annulé recrédite les points dépensés. */
    public void liberer(Recompense r) {
        if (r.regleId() != null && r.montant() > 0) {
            promotions.libererBudget(r.regleId(), r.montant());
        }
        if (r.type() == TypeRecompense.ECHANGE_POINTS) {
            int depenses = (int) (r.montant() / conf.valeurEchange()) * conf.pointsParEchange();
            points.enregistrer(r.chauffeurId(), depenses, "Échange annulé", "echange-annule-" + r.id());
        }
    }

    private void reprendre(Recompense r) {
        if (r.regleId() != null && r.montant() > 0 && !promotions.consommerBudget(r.regleId(), r.montant())) {
            LOG.warn("Récompense {} versée après relance alors que le budget de la règle est épuisé", r.id());
        }
        if (r.type() == TypeRecompense.ECHANGE_POINTS) {
            int depenses = (int) (r.montant() / conf.valeurEchange()) * conf.pointsParEchange();
            points.enregistrer(r.chauffeurId(), -depenses, "Échange versé après relance", "echange-repris-" + r.id());
        }
    }

    public static String libelle(Recompense r) {
        if (r.detail() != null && !r.detail().isBlank()) {
            return r.detail();
        }
        return switch (r.type()) {
            case PROMOTION -> "Promotion " + r.periode();
            case CASHBACK -> "Cashback " + r.periode();
            case PARRAINAGE -> "Prime de parrainage";
            case ECHANGE_POINTS -> "Échange de points";
        };
    }

    private static String tronquer(String texte) {
        return texte.length() <= 200 ? texte : texte.substring(0, 200);
    }

    private static Recompense avecStatut(Recompense r, StatutRecompense statut) {
        return new Recompense(r.id(), r.chauffeurId(), r.regleId(), r.type(), r.periode(), r.periodeDebut(),
                r.periodeFin(), r.montant(), r.points(), r.cumulable(), statut, r.filleulId(), r.detail(),
                r.operationYangoId(), r.validePar(), r.motif(), r.creeLe(), r.verseeLe());
    }
}
