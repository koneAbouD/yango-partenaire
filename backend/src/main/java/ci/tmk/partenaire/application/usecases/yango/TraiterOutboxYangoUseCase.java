package ci.tmk.partenaire.application.usecases.yango;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.AlerteYango;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.ParametresOutbox;
import ci.tmk.partenaire.application.domain.yango.ResultatTransactionYango;
import ci.tmk.partenaire.application.domain.yango.StatutOperationYango;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.event.EvenementPublisher;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.OperationYangoRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.OperationYangoService;
import ci.tmk.partenaire.application.services.RechercheVehiculeService;
import ci.tmk.partenaire.application.services.ProfilYangoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Envoi des opérations de l'outbox et suivi de leur statut asynchrone (section 3.3).
 * <p>
 * Les appels Yango sont faits hors transaction ; chaque résultat est enregistré dans une transaction courte qui
 * publie aussi l'événement métier. L'écriture comptable n'est jamais passée avant {@code success}.
 */
public class TraiterOutboxYangoUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(TraiterOutboxYangoUseCase.class);

    private final OperationYangoRepository operations;
    private final OperationYangoService service;
    private final ProfilYangoService profils;
    private final YangoFleetClient client;
    private final ParametresOutbox conf;
    private final EvenementPublisher evenements;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;
    private final RechercheVehiculeService recherche;

    public TraiterOutboxYangoUseCase(OperationYangoRepository operations, OperationYangoService service,
                                     ProfilYangoService profils, YangoFleetClient client, ParametresOutbox conf, EvenementPublisher evenements,
                                     AuditRepository audit, ExecuteurTransactionnel transaction, Clock horloge,
                                     RechercheVehiculeService recherche) {
        this.operations = operations;
        this.service = service;
        this.profils = profils;
        this.client = client;
        this.conf = conf;
        this.evenements = evenements;
        this.audit = audit;
        this.transaction = transaction;
        this.horloge = horloge;
        this.recherche = recherche;
    }

    /** Envoie les opérations {@code A_ENVOYER} dont l'heure est venue. Renvoie le nombre traité. */
    public int envoyerOperationsEnAttente() {
        List<OperationYango> lot = transaction.executer(
                () -> operations.aTraiter(StatutOperationYango.A_ENVOYER, horloge.instant(), conf.tailleLot()));
        lot.forEach(this::envoyer);
        return lot.size();
    }

    /** Interroge le statut des opérations {@code EN_COURS}. Renvoie le nombre traité. */
    public int verifierOperationsEnCours() {
        List<OperationYango> lot = transaction.executer(
                () -> operations.aTraiter(StatutOperationYango.EN_COURS, horloge.instant(), conf.tailleLot()));
        lot.forEach(this::verifier);
        return lot.size();
    }

    private void envoyer(OperationYango op) {
        if (op.type() == TypeOperationYango.CREATION_PROFIL) {
            creerProfil(op);
            return;
        }
        if (op.type() == TypeOperationYango.CHANGEMENT_REGLE) {
            changerRegle(op);
            return;
        }
        if (op.type() == TypeOperationYango.CREATION_VEHICULE) {
            creerVehicule(op);
            return;
        }
        EcritureSoldeYango ecriture = service.lireEcriture(op);
        ResultatTransactionYango resultat;
        try {
            resultat = client.ecrireSurSolde(ecriture, op.idempotencyToken());
        } catch (SaisieManuelleRequiseException e) {
            transaction.executer(() -> {
                operations.passerEnSaisieManuelle(op.id());
                alerter("SAISIE_MANUELLE", "Opération " + op.type() + " de " + op.montant()
                        + " FCFA à saisir dans le Control room", op);
            });
            return;
        } catch (YangoApiException e) {
            gererErreurEnvoi(op, e);
            return;
        }
        transaction.executer(() -> {
            audit.tracer(Roles.SYSTEME, "YANGO_ECRITURE", OperationYangoService.entite(op),
                    Map.of("jeton", op.idempotencyToken(), "montant", op.montant()),
                    Map.of("yangoId", resultat.id(), "statut", resultat.statut().name()));
            appliquerResultat(op, resultat, 0);
        });
    }

    /** Création de profil : réponse synchrone, l'identifiant Yango du chauffeur est la référence. */
    private void creerProfil(OperationYango op) {
        String yangoDriverId;
        try {
            yangoDriverId = client.creerProfilChauffeur(profils.preparer(UUID.fromString(op.refInterne())),
                    op.idempotencyToken());
        } catch (SaisieManuelleRequiseException e) {
            transaction.executer(() -> {
                operations.passerEnSaisieManuelle(op.id());
                alerter("SAISIE_MANUELLE", "Profil chauffeur à créer dans le Control room", op);
            });
            return;
        } catch (YangoApiException e) {
            gererErreurEnvoi(op, e);
            return;
        }
        transaction.executer(() -> {
            audit.tracer(Roles.SYSTEME, "YANGO_CREATION_PROFIL", OperationYangoService.entite(op),
                    Map.of("jeton", op.idempotencyToken()), Map.of("yangoDriverId", yangoDriverId));
            operations.terminer(op.id(), StatutOperationYango.SUCCES, yangoDriverId, null, null, null);
            evenements.publier(new OperationYangoTerminee(op.id(), op.type(), null, op.refInterne(), 0, true,
                    yangoDriverId, null));
        });
    }

    /**
     * Véhicule d'un dossier (ADR 0019) : repris s'il est déjà dans le parc (même plaque, ou réponse perdue lors d'un
     * premier envoi), créé sinon, puis lié au chauffeur. Les deux appels sont rejouables.
     */
    private void creerVehicule(OperationYango op) {
        String yangoCarId;
        try {
            VehiculeACreer v = profils.vehicule(UUID.fromString(op.refInterne()));
            yangoCarId = recherche.parPlaque(v.immatriculation())
                    .map(VehiculeParcYango::yangoCarId)
                    .orElseGet(() -> client.creerVehicule(v, op.idempotencyToken()));
            client.lierVehicule(op.yangoDriverId(), yangoCarId);
        } catch (SaisieManuelleRequiseException e) {
            transaction.executer(() -> {
                operations.passerEnSaisieManuelle(op.id());
                alerter("SAISIE_MANUELLE", "Véhicule du chauffeur à créer et lier dans le Control room", op);
            });
            return;
        } catch (YangoApiException e) {
            gererErreurEnvoi(op, e);
            return;
        }
        transaction.executer(() -> {
            audit.tracer(Roles.SYSTEME, "YANGO_CREATION_VEHICULE", OperationYangoService.entite(op),
                    Map.of("jeton", op.idempotencyToken()), Map.of("yangoCarId", yangoCarId));
            operations.terminer(op.id(), StatutOperationYango.SUCCES, yangoCarId, null, null, null);
            evenements.publier(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(), op.refInterne(), 0,
                    true, yangoCarId, null));
        });
    }

    /** Changement de règle de travail : réponse synchrone, la règle appliquée est la référence. */
    private void changerRegle(OperationYango op) {
        String workRuleId = service.lireRegleCible(op);
        try {
            client.changerRegleTravail(op.yangoDriverId(), workRuleId);
        } catch (SaisieManuelleRequiseException e) {
            transaction.executer(() -> {
                operations.passerEnSaisieManuelle(op.id());
                alerter("SAISIE_MANUELLE", "Règle de travail " + workRuleId + " à appliquer dans le Control room", op);
            });
            return;
        } catch (YangoApiException e) {
            gererErreurEnvoi(op, e);
            return;
        }
        transaction.executer(() -> {
            audit.tracer(Roles.SYSTEME, "YANGO_CHANGEMENT_REGLE", OperationYangoService.entite(op),
                    Map.of("jeton", op.idempotencyToken()), Map.of("workRuleId", workRuleId));
            operations.terminer(op.id(), StatutOperationYango.SUCCES, workRuleId, null, null, null);
            evenements.publier(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(), op.refInterne(), 0,
                    true, workRuleId, null));
        });
    }

    private void verifier(OperationYango op) {
        ResultatTransactionYango resultat;
        try {
            resultat = client.statutTransaction(op.yangoDriverId(), op.yangoId(), op.version());
        } catch (SaisieManuelleRequiseException e) {
            transaction.executer(() -> operations.passerEnSaisieManuelle(op.id()));
            return;
        } catch (YangoApiException e) {
            // Statut inconnu : on ne conclut jamais à un échec, on réessaie plus tard.
            int verifications = op.verifications() + 1;
            boolean alerte = verifications >= conf.delaisVerification().size() && !op.alerteEmise();
            transaction.executer(() -> {
                operations.enregistrerVerification(op.id(), verifications,
                        horloge.instant().plus(delai(conf.delaisVerification(), verifications)), alerte, e.getMessage());
                if (alerte) {
                    alerter("STATUT_INCONNU", "Statut Yango illisible pour l'opération " + op.id() + " : "
                            + e.getMessage(), op);
                }
            });
            return;
        }
        transaction.executer(() -> appliquerResultat(op, resultat, op.verifications() + 1));
    }

    private void appliquerResultat(OperationYango op, ResultatTransactionYango resultat, int verifications) {
        switch (resultat.statut()) {
            case SUCCESS -> {
                operations.terminer(op.id(), StatutOperationYango.SUCCES, resultat.id(), resultat.version(), null, null);
                evenements.publier(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(),
                        op.refInterne(), op.montant(), true, resultat.id(), null));
            }
            case FAIL -> {
                String motif = resultat.description() != null ? resultat.description() : "Refusée par Yango";
                operations.terminer(op.id(), StatutOperationYango.ECHEC, resultat.id(), resultat.version(), motif, null);
                evenements.publier(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(),
                        op.refInterne(), op.montant(), false, resultat.id(), motif));
                alerter("ECHEC_" + op.type(), "Yango a refusé l'opération " + op.type() + " : " + motif, op);
            }
            case IN_PROGRESS -> {
                if (op.statut() == StatutOperationYango.A_ENVOYER) {
                    operations.enregistrerEnvoiEnCours(op.id(), resultat.id(), resultat.version(),
                            horloge.instant().plus(conf.delaisVerification().getFirst()));
                } else {
                    boolean alerte = verifications >= conf.delaisVerification().size() && !op.alerteEmise();
                    operations.enregistrerVerification(op.id(), verifications,
                            horloge.instant().plus(delai(conf.delaisVerification(), verifications)), alerte, null);
                    if (alerte) {
                        alerter("TRANSACTION_BLOQUEE", "Transaction Yango toujours en cours après "
                                + verifications + " vérifications", op);
                    }
                }
            }
        }
    }

    private void gererErreurEnvoi(OperationYango op, YangoApiException e) {
        if (e.transitoire()) {
            // Même jeton au prochain envoi : Yango ne créera pas de doublon.
            int tentatives = op.tentatives() + 1;
            boolean alerte = tentatives >= conf.alerteApresTentatives() && !op.alerteEmise();
            Instant prochain = horloge.instant().plus(delai(conf.delaisRenvoi(), tentatives - 1));
            transaction.executer(() -> {
                operations.enregistrerRenvoi(op.id(), tentatives, prochain, alerte, e.getMessage());
                if (alerte) {
                    alerter("ENVOI_IMPOSSIBLE", "Envoi Yango impossible après " + tentatives + " tentatives : "
                            + e.getMessage(), op);
                }
            });
            LOG.info("Envoi Yango {} reporté ({}), tentative {}", op.id(), e.getMessage(), tentatives);
            return;
        }
        String motif = e.droitsInsuffisants()
                ? "Droits insuffisants : la clé API n'a pas le droit d'écrire des transactions (basculer en mode MANUEL)"
                : "Rejet Yango HTTP " + e.statut() + " : " + e.getMessage();
        transaction.executer(() -> {
            operations.terminer(op.id(), StatutOperationYango.ECHEC, null, null, motif, null);
            audit.tracer(Roles.SYSTEME, "YANGO_ECRITURE_REJETEE", OperationYangoService.entite(op),
                    Map.of("jeton", op.idempotencyToken()), Map.of("statutHttp", e.statut(), "motif", motif));
            evenements.publier(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(),
                    op.refInterne(), op.montant() == null ? 0 : op.montant(), false, null, motif));
            alerter(e.droitsInsuffisants() ? "DROITS_INSUFFISANTS" : "REJET_" + e.statut(), motif, op);
        });
    }

    private void alerter(String code, String message, OperationYango op) {
        LOG.warn("Alerte Yango {} sur l'opération {} : {}", code, op.id(), message);
        evenements.publier(new AlerteYango(code, message, op.id()));
    }

    private static Duration delai(List<Duration> delais, int rang) {
        return delais.get(Math.min(Math.max(rang, 0), delais.size() - 1));
    }
}
