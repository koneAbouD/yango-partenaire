package ci.tmk.partenaire.yango.internal;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.commun.ExceptionMetier;
import ci.tmk.partenaire.commun.RessourceIntrouvableException;
import ci.tmk.partenaire.commun.audit.AuditService;
import ci.tmk.partenaire.yango.EcritureSoldeYango;
import ci.tmk.partenaire.yango.OperationYango;
import ci.tmk.partenaire.yango.OperationYangoService;
import ci.tmk.partenaire.yango.OperationYangoTerminee;
import ci.tmk.partenaire.yango.StatutOperationYango;
import ci.tmk.partenaire.yango.TypeOperationYango;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OperationYangoServiceImpl implements OperationYangoService {

    private final OperationYangoRepository operations;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher evenements;
    private final AuditService audit;

    OperationYangoServiceImpl(OperationYangoRepository operations, ObjectMapper objectMapper,
                              ApplicationEventPublisher evenements, AuditService audit) {
        this.operations = operations;
        this.objectMapper = objectMapper;
        this.evenements = evenements;
        this.audit = audit;
    }

    @Override
    @Transactional
    public UUID planifierEcriture(TypeOperationYango type, UUID chauffeurId, String refInterne,
                                  EcritureSoldeYango ecriture, String creePar) {
        if (type == TypeOperationYango.CREATION_PROFIL || type == TypeOperationYango.CHANGEMENT_REGLE) {
            throw new IllegalArgumentException("Le type " + type + " n'est pas une écriture sur le solde");
        }
        String jeton = JetonIdempotence.pour(type, refInterne, 0);
        OperationYango nouvelle = new OperationYango(UUID.randomUUID(), type, chauffeurId, ecriture.yangoDriverId(),
                ecriture.montant(), jeton, refInterne, null, null, StatutOperationYango.A_ENVOYER,
                0, 0, 0, null, false, null, null, versJson(ecriture), null, creePar);
        operations.inserer(nouvelle);
        // En cas de doublon, l'opération existante (même jeton) est renvoyée.
        return operations.parJeton(jeton).orElseThrow().id();
    }

    @Override
    @Transactional(readOnly = true)
    public OperationYango lire(UUID operationId) {
        return operations.parId(operationId)
                .orElseThrow(() -> new RessourceIntrouvableException("Opération Yango", operationId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationYango> operationsAQuestionner(int limite) {
        List<OperationYango> resultat = new java.util.ArrayList<>(operations.parStatuts(
                List.of(StatutOperationYango.ECHEC, StatutOperationYango.SAISIE_MANUELLE), limite));
        resultat.addAll(operations.alertesEnCours(limite));
        return resultat;
    }

    @Override
    @Transactional
    public OperationYango relancer(UUID operationId, String par) {
        OperationYango op = verrouiller(operationId);
        if (op.statut() != StatutOperationYango.ECHEC) {
            throw new ExceptionMetier("OPERATION_NON_RELANCABLE",
                    "Seule une opération en échec peut être relancée (statut actuel : " + op.statut() + ")");
        }
        int relances = op.relances() + 1;
        operations.relancer(op.id(), relances, JetonIdempotence.pour(op.type(), op.refInterne(), relances));
        audit.tracer(par, "YANGO_RELANCE", entite(op), Map.of("statut", op.statut()), Map.of("relance", relances));
        return lire(op.id());
    }

    @Override
    @Transactional
    public OperationYango confirmerSaisieManuelle(UUID operationId, String referenceYango, String par) {
        OperationYango op = verrouiller(operationId);
        if (op.statut() != StatutOperationYango.SAISIE_MANUELLE) {
            throw new ExceptionMetier("OPERATION_NON_MANUELLE", "L'opération n'attend pas de saisie manuelle");
        }
        if (referenceYango == null || referenceYango.isBlank()) {
            throw new ExceptionMetier("REFERENCE_OBLIGATOIRE", "La référence de l'opération Yango est obligatoire");
        }
        operations.terminer(op.id(), StatutOperationYango.SUCCES, null, null, null, referenceYango);
        audit.tracer(par, "YANGO_SAISIE_MANUELLE", entite(op), null, Map.of("reference", referenceYango));
        evenements.publishEvent(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(), op.refInterne(),
                op.montant(), true, referenceYango, null));
        return lire(op.id());
    }

    @Override
    @Transactional
    public OperationYango abandonner(UUID operationId, String motif, String par) {
        OperationYango op = verrouiller(operationId);
        if (op.statut() != StatutOperationYango.SAISIE_MANUELLE) {
            throw new ExceptionMetier("OPERATION_NON_MANUELLE", "Seule une saisie manuelle en attente peut être abandonnée");
        }
        if (motif == null || motif.isBlank()) {
            throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Le motif d'abandon est obligatoire");
        }
        String erreur = "Abandonnée : " + motif;
        operations.terminer(op.id(), StatutOperationYango.ECHEC, null, null, erreur, null);
        audit.tracer(par, "YANGO_ABANDON", entite(op), null, Map.of("motif", motif));
        evenements.publishEvent(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(), op.refInterne(),
                op.montant(), false, null, erreur));
        return lire(op.id());
    }

    private OperationYango verrouiller(UUID operationId) {
        return operations.parIdPourMiseAJour(operationId)
                .orElseThrow(() -> new RessourceIntrouvableException("Opération Yango", operationId));
    }

    private String versJson(EcritureSoldeYango ecriture) {
        try {
            return objectMapper.writeValueAsString(ecriture);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static String entite(OperationYango op) {
        return "operation_yango:" + op.id();
    }
}
