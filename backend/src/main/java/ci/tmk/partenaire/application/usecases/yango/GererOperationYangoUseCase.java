package ci.tmk.partenaire.application.usecases.yango;

import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.yango.JetonIdempotence;
import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.StatutOperationYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.event.EvenementPublisher;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.OperationYangoRepository;
import ci.tmk.partenaire.application.services.OperationYangoService;
import org.springframework.transaction.annotation.Transactional;

/**
 * Actions administratives sur une opération Yango : relance après échec (nouveau jeton), confirmation ou
 * abandon d'une saisie manuelle dans le Control room.
 */
public class GererOperationYangoUseCase {

    private final OperationYangoRepository operations;
    private final EvenementPublisher evenements;
    private final AuditRepository audit;

    public GererOperationYangoUseCase(OperationYangoRepository operations, EvenementPublisher evenements,
                                      AuditRepository audit) {
        this.operations = operations;
        this.evenements = evenements;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public OperationYango lire(UUID operationId) {
        return operations.findById(operationId)
                .orElseThrow(() -> new RessourceIntrouvableException("Opération Yango", operationId));
    }

    /** Relance d'une opération en échec : nouveau jeton, nouvel envoi. */
    @Transactional
    public OperationYango relancer(UUID operationId, String par) {
        OperationYango op = verrouiller(operationId);
        if (op.statut() != StatutOperationYango.ECHEC) {
            throw new ExceptionMetier("OPERATION_NON_RELANCABLE",
                    "Seule une opération en échec peut être relancée (statut actuel : " + op.statut() + ")");
        }
        int relances = op.relances() + 1;
        operations.relancer(op.id(), relances, JetonIdempotence.pour(op.type(), op.refInterne(), relances));
        audit.tracer(par, "YANGO_RELANCE", OperationYangoService.entite(op), Map.of("statut", op.statut()),
                Map.of("relance", relances));
        return lire(op.id());
    }

    /** Confirme une opération faite à la main dans le Control room (mode « saisie manuelle »). */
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
        audit.tracer(par, "YANGO_SAISIE_MANUELLE", OperationYangoService.entite(op), null,
                Map.of("reference", referenceYango));
        evenements.publier(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(), op.refInterne(),
                op.montant() == null ? 0 : op.montant(), true, referenceYango, null));
        return lire(op.id());
    }

    /** Abandonne une opération en saisie manuelle (elle ne sera pas faite). */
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
        audit.tracer(par, "YANGO_ABANDON", OperationYangoService.entite(op), null, Map.of("motif", motif));
        evenements.publier(new OperationYangoTerminee(op.id(), op.type(), op.chauffeurId(), op.refInterne(),
                op.montant() == null ? 0 : op.montant(), false, null, erreur));
        return lire(op.id());
    }

    private OperationYango verrouiller(UUID operationId) {
        return operations.findByIdPourMiseAJour(operationId)
                .orElseThrow(() -> new RessourceIntrouvableException("Opération Yango", operationId));
    }
}
