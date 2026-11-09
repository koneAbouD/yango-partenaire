package ci.tmk.partenaire.yango.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import ci.tmk.partenaire.commun.audit.AuditService;
import ci.tmk.partenaire.commun.securite.Roles;
import ci.tmk.partenaire.yango.AlerteYango;
import ci.tmk.partenaire.yango.EcritureSoldeYango;
import ci.tmk.partenaire.yango.OperationYango;
import ci.tmk.partenaire.yango.OperationYangoTerminee;
import ci.tmk.partenaire.yango.ResultatTransactionYango;
import ci.tmk.partenaire.yango.SaisieManuelleRequiseException;
import ci.tmk.partenaire.yango.StatutOperationYango;
import ci.tmk.partenaire.yango.YangoApiException;
import ci.tmk.partenaire.yango.YangoFleetClient;
import ci.tmk.partenaire.yango.YangoProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Envoi des opérations de l'outbox et suivi de leur statut asynchrone (section 3.3).
 * <p>
 * Les appels Yango sont faits hors transaction ; chaque résultat est enregistré dans une transaction courte qui
 * publie aussi l'événement métier. L'écriture comptable n'est jamais passée avant {@code success}.
 */
@Component
public class TraitementOutboxYango {

    private static final Logger LOG = LoggerFactory.getLogger(TraitementOutboxYango.class);

    private final OperationYangoRepository operations;
    private final YangoFleetClient client;
    private final YangoProperties.Outbox conf;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher evenements;
    private final AuditService audit;
    private final TransactionTemplate transaction;
    private final Clock horloge;

    TraitementOutboxYango(OperationYangoRepository operations, YangoFleetClient client, YangoProperties proprietes,
                          ObjectMapper objectMapper, ApplicationEventPublisher evenements, AuditService audit,
                          TransactionTemplate transaction, Clock horloge) {
        this.operations = operations;
        this.client = client;
        this.conf = proprietes.outbox();
        this.objectMapper = objectMapper;
        this.evenements = evenements;
        this.audit = audit;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    /** Envoie les opérations {@code A_ENVOYER} dont l'heure est venue. Renvoie le nombre traité. */
    public int envoyerOperationsEnAttente() {
        List<OperationYango> lot = operations.aTraiter(StatutOperationYango.A_ENVOYER, horloge.instant(), conf.tailleLot());
        lot.forEach(this::envoyer);
        return lot.size();
    }

    /** Interroge le statut des opérations {@code EN_COURS}. Renvoie le nombre traité. */
    public int verifierOperationsEnCours() {
        List<OperationYango> lot = operations.aTraiter(StatutOperationYango.EN_COURS, horloge.instant(), conf.tailleLot());
        lot.forEach(this::verifier);
        return lot.size();
    }

    void envoyer(OperationYango op) {
        EcritureSoldeYango ecriture = lireEcriture(op);
        ResultatTransactionYango resultat;
        try {
            resultat = client.ecrireSurSolde(ecriture, op.idempotencyToken());
        } catch (SaisieManuelleRequiseException e) {
            transaction.executeWithoutResult(s -> {
                operations.passerEnSaisieManuelle(op.id());
                alerter("SAISIE_MANUELLE", "Opération " + op.type() + " de " + op.montant()
                        + " FCFA à saisir dans le Control room", op);
            });
            return;
        } catch (YangoApiException e) {
            gererErreurEnvoi(op, e);
            return;
        }
        transaction.executeWithoutResult(s -> {
            audit.tracer(Roles.SYSTEME, "YANGO_ECRITURE", OperationYangoServiceImpl.entite(op),
                    Map.of("jeton", op.idempotencyToken(), "montant", op.montant()),
                    Map.of("yangoId", resultat.id(), "statut", resultat.statut().name()));
            appliquerResultat(op, resultat, 0);
        });
    }

    void verifier(OperationYango op) {
        ResultatTransactionYango resultat;
        try {
            resultat = client.statutTransaction(op.yangoDriverId(), op.yangoId(), op.version());
        } catch (SaisieManuelleRequiseException e) {
            transaction.executeWithoutResult(s -> operations.passerEnSaisieManuelle(op.id()));
            return;
        } catch (YangoApiException e) {
            // Statut inconnu : on ne conclut jamais à un échec, on réessaie plus tard.
            int verifications = op.verifications() + 1;
            boolean alerte = verifications >= conf.delaisVerification().size() && !op.alerteEmise();
            transaction.executeWithoutResult(s -> {
                operations.enregistrerVerification(op.id(), verifications,
                        horloge.instant().plus(delai(conf.delaisVerification(), verifications)), alerte, e.getMessage());
                if (alerte) {
                    alerter("STATUT_INCONNU", "Statut Yango illisible pour l'opération " + op.id() + " : "
                            + e.getMessage(), op);
                }
            });
            return;
        }
        transaction.executeWithoutResult(s -> appliquerResultat(op, resultat, op.verifications() + 1));
    }

    private void appliquerResultat(OperationYango op, ResultatTransactionYango resultat, int verifications) {
        switch (resultat.statut()) {
            case SUCCESS -> {
                operations.terminer(op.id(), StatutOperationYango.SUCCES, resultat.id(), resultat.version(), null, null);
                evenements.publishEvent(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(),
                        op.refInterne(), op.montant(), true, resultat.id(), null));
            }
            case FAIL -> {
                String motif = resultat.description() != null ? resultat.description() : "Refusée par Yango";
                operations.terminer(op.id(), StatutOperationYango.ECHEC, resultat.id(), resultat.version(), motif, null);
                evenements.publishEvent(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(),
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
            transaction.executeWithoutResult(s -> {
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
        transaction.executeWithoutResult(s -> {
            operations.terminer(op.id(), StatutOperationYango.ECHEC, null, null, motif, null);
            audit.tracer(Roles.SYSTEME, "YANGO_ECRITURE_REJETEE", OperationYangoServiceImpl.entite(op),
                    Map.of("jeton", op.idempotencyToken()), Map.of("statutHttp", e.statut(), "motif", motif));
            evenements.publishEvent(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(),
                    op.refInterne(), op.montant(), false, null, motif));
            alerter(e.droitsInsuffisants() ? "DROITS_INSUFFISANTS" : "REJET_" + e.statut(), motif, op);
        });
    }

    private void alerter(String code, String message, OperationYango op) {
        LOG.warn("Alerte Yango {} sur l'opération {} : {}", code, op.id(), message);
        evenements.publishEvent(new AlerteYango(code, message, op.id()));
    }

    private static Duration delai(List<Duration> delais, int rang) {
        return delais.get(Math.min(Math.max(rang, 0), delais.size() - 1));
    }

    private EcritureSoldeYango lireEcriture(OperationYango op) {
        try {
            return objectMapper.readValue(op.payload(), EcritureSoldeYango.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Payload illisible pour l'opération " + op.id(), e);
        }
    }
}
