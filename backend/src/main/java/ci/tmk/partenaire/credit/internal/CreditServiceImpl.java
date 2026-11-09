package ci.tmk.partenaire.credit.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.chauffeur.ChauffeurService;
import ci.tmk.partenaire.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.chauffeur.StatutChauffeur;
import ci.tmk.partenaire.commun.ExceptionMetier;
import ci.tmk.partenaire.commun.RessourceIntrouvableException;
import ci.tmk.partenaire.commun.audit.AuditService;
import ci.tmk.partenaire.commun.securite.Roles;
import ci.tmk.partenaire.comptabilite.Comptes;
import ci.tmk.partenaire.comptabilite.JournalComptable;
import ci.tmk.partenaire.comptabilite.LigneEcriture;
import ci.tmk.partenaire.comptabilite.PieceComptable;
import ci.tmk.partenaire.comptabilite.SoldeChauffeur;
import ci.tmk.partenaire.credit.Avance;
import ci.tmk.partenaire.credit.CanalRemboursement;
import ci.tmk.partenaire.credit.CreditService;
import ci.tmk.partenaire.credit.Echeance;
import ci.tmk.partenaire.credit.Remboursement;
import ci.tmk.partenaire.credit.SituationChauffeur;
import ci.tmk.partenaire.credit.StatutAvance;
import ci.tmk.partenaire.fidelite.NiveauxFidelite;
import ci.tmk.partenaire.fidelite.ParametresNiveau;
import ci.tmk.partenaire.notification.Canal;
import ci.tmk.partenaire.notification.Destinataire;
import ci.tmk.partenaire.notification.Notifications;
import ci.tmk.partenaire.yango.EcritureSoldeYango;
import ci.tmk.partenaire.yango.OperationYangoService;
import ci.tmk.partenaire.yango.TypeOperationYango;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CreditServiceImpl implements CreditService {

    static final String SYSTEME = Roles.SYSTEME;

    private final AvanceRepository avances;
    private final Encaissements encaissements;
    private final ChauffeurService chauffeurs;
    private final NiveauxFidelite niveaux;
    private final JournalComptable journal;
    private final OperationYangoService operationsYango;
    private final Notifications notifications;
    private final AuditService audit;
    private final CreditProperties conf;
    private final JdbcClient jdbc;
    private final Clock horloge;

    CreditServiceImpl(AvanceRepository avances, Encaissements encaissements, ChauffeurService chauffeurs,
                      NiveauxFidelite niveaux, JournalComptable journal, OperationYangoService operationsYango,
                      Notifications notifications, AuditService audit, CreditProperties conf, JdbcClient jdbc,
                      Clock horloge) {
        this.avances = avances;
        this.encaissements = encaissements;
        this.chauffeurs = chauffeurs;
        this.niveaux = niveaux;
        this.journal = journal;
        this.operationsYango = operationsYango;
        this.notifications = notifications;
        this.audit = audit;
        this.conf = conf;
        this.jdbc = jdbc;
        this.horloge = horloge;
    }

    // ------------------------------------------------------------------ demande et validation

    @Override
    @Transactional
    public Avance demander(UUID chauffeurId, long montant, String par, String cleIdempotence) {
        Optional<UUID> existante = avances.parCle(cleIdempotence);
        if (existante.isPresent()) {
            return lire(existante.get());
        }
        if (montant <= 0) {
            throw new ExceptionMetier("MONTANT_INVALIDE", "Le montant doit être strictement positif");
        }
        FicheChauffeur chauffeur = chauffeurs.lire(chauffeurId);
        ParametresNiveau niveau = niveaux.parametres(chauffeur.niveau());

        // Verrou par chauffeur : deux demandes simultanées ne peuvent pas dépasser le plafond (scénario 2).
        SoldeChauffeur solde = journal.verrouillerSolde(chauffeurId);
        List<String> blocages = motifsBlocage(chauffeur);
        if (!blocages.isEmpty()) {
            throw new ExceptionMetier("AVANCE_BLOQUEE", "Nouvelle avance impossible : " + String.join(" ; ", blocages));
        }
        long plafond = plafond(chauffeur, niveau);
        long disponible = RegleCredit.creditDisponible(plafond, solde.encours(), solde.enAttente());
        if (montant > disponible) {
            throw new ExceptionMetier("CREDIT_INSUFFISANT",
                    "Crédit disponible : " + disponible + " FCFA (plafond " + plafond + " FCFA)");
        }

        UUID id = UUID.randomUUID();
        avances.inserer(id, chauffeurId, montant, niveau.code(), par, cleIdempotence);
        journal.ajusterEnAttente(chauffeurId, montant);
        audit.tracer(par, "AVANCE_DEMANDEE", "avance:" + id, null, Map.of("montant", montant, "chauffeur", chauffeurId));

        if (niveau.validationAuto() && montant <= conf.seuilValidationAuto()) {
            return validerEtRecharger(avances.verrouiller(id).orElseThrow(), chauffeur, SYSTEME);
        }
        notifications.alerter("AVANCE_A_VALIDER", Map.of("chauffeur", chauffeur.nomComplet(), "montant", montant),
                id.toString(), Roles.GESTIONNAIRE);
        return lire(id);
    }

    @Override
    @Transactional
    public Avance valider(UUID avanceId, String par) {
        Avance avance = verrouiller(avanceId);
        if (avance.statut() != StatutAvance.DEMANDEE) {
            throw new ExceptionMetier("AVANCE_NON_VALIDABLE", "L'avance n'est pas en attente de validation ("
                    + avance.statut() + ")");
        }
        if (avance.montant() > conf.seuilDoubleValidation()) {
            if (avance.premiereValidationPar() == null) {
                avances.majChamps(avanceId, "premiere_validation_par = :par", Map.of("par", par));
                audit.tracer(par, "AVANCE_PREMIERE_VALIDATION", "avance:" + avanceId, null, Map.of("montant", avance.montant()));
                return lire(avanceId);
            }
            if (avance.premiereValidationPar().equals(par)) {
                throw new ExceptionMetier("DOUBLE_VALIDATION_REQUISE",
                        "Au-delà de " + conf.seuilDoubleValidation() + " FCFA, un second gestionnaire doit valider");
            }
        }
        return validerEtRecharger(avance, chauffeurs.lire(avance.chauffeurId()), par);
    }

    /** VALIDEE puis RECHARGE_EN_COURS : la recharge est planifiée dans l'outbox, dans la même transaction. */
    private Avance validerEtRecharger(Avance avance, FicheChauffeur chauffeur, String par) {
        avance.statut().verifierTransition(StatutAvance.VALIDEE).verifierTransition(StatutAvance.RECHARGE_EN_COURS);
        if (chauffeur.yangoDriverId() == null) {
            throw new ExceptionMetier("PROFIL_YANGO_ABSENT", "Le chauffeur n'a pas de profil Yango");
        }
        UUID operation = operationsYango.planifierEcriture(TypeOperationYango.TOPUP, chauffeur.id(),
                avance.id().toString(),
                EcritureSoldeYango.recharge(chauffeur.yangoDriverId(), avance.montant(), "Avance de recharge partenaire"),
                par);
        avances.majChamps(avance.id(), """
                        statut = 'RECHARGE_EN_COURS', valide_par = :par, valide_le = :le, operation_yango_id = :op
                        """,
                Map.of("par", par, "le", Timestamp.from(horloge.instant()), "op", operation));
        audit.tracer(par, "AVANCE_VALIDEE", "avance:" + avance.id(), Map.of("statut", avance.statut()),
                Map.of("statut", StatutAvance.RECHARGE_EN_COURS, "operationYango", operation));
        return lire(avance.id());
    }

    @Override
    @Transactional
    public Avance refuser(UUID avanceId, String motif, String par) {
        exigerMotif(motif);
        Avance avance = verrouiller(avanceId);
        avance.statut().verifierTransition(StatutAvance.REFUSEE);
        avances.majChamps(avanceId, "statut = 'REFUSEE', motif_refus = :motif, valide_par = :par, valide_le = :le",
                Map.of("motif", motif, "par", par, "le", Timestamp.from(horloge.instant())));
        journal.ajusterEnAttente(avance.chauffeurId(), -avance.montant());
        audit.tracer(par, "AVANCE_REFUSEE", "avance:" + avanceId, null, Map.of("motif", motif));
        notifierChauffeur(avance.chauffeurId(), "RECHARGE_REFUSEE",
                Map.of("montant", avance.montant(), "motif", motif), avanceId);
        return lire(avanceId);
    }

    // ------------------------------------------------------------------ annulation et contentieux

    @Override
    @Transactional
    public Avance annuler(UUID avanceId, String motif, String par) {
        exigerMotif(motif);
        Avance avance = verrouiller(avanceId);
        if (!StatutAvance.OUVERTS.contains(avance.statut())) {
            throw new TransitionInterditeExceptionAdaptee(avance.statut());
        }
        if (avance.annulationDemandeePar() == null) {
            avances.majChamps(avanceId, "annulation_demandee_par = :par, annulation_motif = :motif",
                    Map.of("par", par, "motif", motif));
            audit.tracer(par, "REMISE_DEMANDEE", "avance:" + avanceId, null, Map.of("motif", motif));
            return lire(avanceId);
        }
        if (avance.annulationDemandeePar().equals(par)) {
            throw new ExceptionMetier("DOUBLE_VALIDATION_REQUISE",
                    "Une remise de dette doit être confirmée par un second administrateur");
        }
        avance.statut().verifierTransition(StatutAvance.ANNULEE);
        long reste = avance.resteDu();
        avances.annulerEcheancesOuvertes(avanceId);
        avances.majChamps(avanceId, "statut = 'ANNULEE', annulee_par = :par, annulee_le = :le",
                Map.of("par", par, "le", Timestamp.from(horloge.instant())));
        if (reste > 0) {
            journal.enregistrer(new PieceComptable("REMISE_DETTE", avanceId.toString(),
                    "Remise : " + avance.annulationMotif(), par,
                    List.of(LigneEcriture.debit(Comptes.REMISES, reste),
                            LigneEcriture.credit(Comptes.creanceChauffeur(avance.chauffeurId()), reste))));
        }
        audit.tracer(par, "REMISE_CONFIRMEE", "avance:" + avanceId,
                Map.of("demandeePar", avance.annulationDemandeePar()), Map.of("montantRemis", reste));
        return lire(avanceId);
    }

    @Override
    @Transactional
    public Avance passerEnContentieux(UUID avanceId, String motif, String par) {
        exigerMotif(motif);
        Avance avance = verrouiller(avanceId);
        avance.statut().verifierTransition(StatutAvance.CONTENTIEUX);
        avances.majChamps(avanceId, "statut = 'CONTENTIEUX', contentieux_le = :le",
                Map.of("le", Timestamp.from(horloge.instant())));
        audit.tracer(par, "CONTENTIEUX", "avance:" + avanceId, Map.of("statut", avance.statut()), Map.of("motif", motif));
        return lire(avanceId);
    }

    // ------------------------------------------------------------------ remboursements

    @Override
    @Transactional
    public Remboursement rembourserEnEspeces(UUID chauffeurId, long montant, String reference, String par,
                                             String cleIdempotence) {
        Optional<Remboursement> existant = avances.remboursementParCle(cleIdempotence);
        if (existant.isPresent()) {
            return existant.get();
        }
        chauffeurs.lire(chauffeurId);
        Remboursement remboursement = encaissements.encaisser(chauffeurId, montant, CanalRemboursement.ESPECES,
                reference, par, Comptes.caisse(par), null, cleIdempotence, false);
        audit.tracer(par, "REMBOURSEMENT_ESPECES", "remboursement:" + remboursement.id(), null,
                Map.of("chauffeur", chauffeurId, "montant", montant));
        return remboursement;
    }

    // ------------------------------------------------------------------ lectures

    @Override
    @Transactional(readOnly = true)
    public Avance lire(UUID avanceId) {
        return avances.parId(avanceId).orElseThrow(() -> new RessourceIntrouvableException("Avance", avanceId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Avance> avances(Optional<UUID> chauffeurId, Optional<StatutAvance> statut, int limite) {
        return avances.rechercher(chauffeurId.orElse(null), statut.orElse(null), Math.min(Math.max(limite, 1), 500));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Remboursement> remboursements(UUID chauffeurId, int limite) {
        return avances.remboursements(chauffeurId, Math.min(Math.max(limite, 1), 500));
    }

    @Override
    @Transactional(readOnly = true)
    public SituationChauffeur situation(UUID chauffeurId) {
        FicheChauffeur chauffeur = chauffeurs.lire(chauffeurId);
        ParametresNiveau niveau = niveaux.parametres(chauffeur.niveau());
        SoldeChauffeur solde = jdbc.sql("SELECT encours, en_attente FROM solde_chauffeur WHERE chauffeur_id = :id")
                .param("id", chauffeurId)
                .query((rs, i) -> new SoldeChauffeur(chauffeurId, rs.getLong("encours"), rs.getLong("en_attente")))
                .optional().orElse(new SoldeChauffeur(chauffeurId, 0, 0));
        long plafond = plafond(chauffeur, niveau);
        Optional<Echeance> prochaine = jdbc.sql("""
                        SELECT e.* FROM echeance e JOIN avance a ON a.id = e.avance_id
                         WHERE a.chauffeur_id = :id AND e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                           AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')
                         ORDER BY e.date_echeance LIMIT 1
                        """)
                .param("id", chauffeurId).query(AvanceRepository::lireEcheance).optional();
        return new SituationChauffeur(chauffeurId, chauffeur.nomComplet(), niveau.code(), plafond, solde.encours(),
                solde.enAttente(), RegleCredit.creditDisponible(plafond, solde.encours(), solde.enAttente()),
                prochaine.map(Echeance::dateEcheance).orElse(null), prochaine.map(Echeance::restant).orElse(0L),
                chauffeur.retenueAutorisee(), chauffeur.soldeYango(), 0L, motifsBlocage(chauffeur));
    }

    // ------------------------------------------------------------------ règles

    long plafond(FicheChauffeur chauffeur, ParametresNiveau niveau) {
        return chauffeur.plafondPersonnalise() != null ? chauffeur.plafondPersonnalise() : niveau.plafondCredit();
    }

    /** Blocages automatiques d'une nouvelle avance (section 4.2), hors plafond. */
    List<String> motifsBlocage(FicheChauffeur chauffeur) {
        List<String> motifs = new ArrayList<>();
        Instant maintenant = horloge.instant();
        if (chauffeur.statut() == StatutChauffeur.BLOQUE) {
            motifs.add("compte bloqué par le partenaire");
        }
        if (chauffeur.yangoDriverId() == null) {
            motifs.add("profil Yango absent");
        }
        if (chauffeur.licencie()) {
            motifs.add("chauffeur retiré du parc Yango");
        }
        if ("not_working".equals(chauffeur.workStatusYango()) && chauffeur.workStatusDepuis() != null
                && chauffeur.workStatusDepuis().isBefore(maintenant.minus(Duration.ofDays(conf.joursInactiviteBlocage())))) {
            motifs.add("inactif chez Yango depuis plus de " + conf.joursInactiviteBlocage() + " jours");
        }
        Optional<Instant> plusAncienRetard = jdbc.sql("""
                        SELECT min(e.date_echeance) FROM echeance e JOIN avance a ON a.id = e.avance_id
                         WHERE a.chauffeur_id = :id
                           AND e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                           AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')
                        """)
                .param("id", chauffeur.id()).query(Timestamp.class).optional().map(Timestamp::toInstant);
        if (plusAncienRetard.isPresent()
                && plusAncienRetard.get().isBefore(maintenant.minus(Duration.ofDays(conf.joursRetardBlocage())))) {
            motifs.add("échéance en retard de plus de " + conf.joursRetardBlocage() + " jours");
        }
        boolean contentieux = jdbc.sql("SELECT count(*) > 0 FROM avance WHERE chauffeur_id = :id AND statut = 'CONTENTIEUX'")
                .param("id", chauffeur.id()).query(Boolean.class).single();
        if (contentieux) {
            motifs.add("dette en contentieux");
        }
        return motifs;
    }

    void notifierChauffeur(UUID chauffeurId, String gabarit, Map<String, Object> variables, UUID reference) {
        FicheChauffeur chauffeur = chauffeurs.lire(chauffeurId);
        notifications.envoyer(Destinataire.chauffeur(chauffeurId, chauffeur.telephone()), gabarit, Set.of(Canal.PUSH),
                variables, reference.toString());
    }

    private Avance verrouiller(UUID avanceId) {
        return avances.verrouiller(avanceId).orElseThrow(() -> new RessourceIntrouvableException("Avance", avanceId));
    }

    private static void exigerMotif(String motif) {
        if (motif == null || motif.isBlank()) {
            throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Le motif est obligatoire");
        }
    }

    static final class TransitionInterditeExceptionAdaptee extends ExceptionMetier {
        TransitionInterditeExceptionAdaptee(StatutAvance statut) {
            super("TRANSITION_INTERDITE", "Remise impossible : l'avance n'est pas une dette ouverte (" + statut + ")");
        }
    }
}
