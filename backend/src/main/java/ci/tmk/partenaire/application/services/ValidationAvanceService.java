package ci.tmk.partenaire.application.services;

import java.time.Clock;
import java.util.Map;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;

/**
 * Validation d'une avance : VALIDEE puis RECHARGE_EN_COURS, la recharge étant planifiée dans l'outbox dans la
 * même transaction. Partagé par la validation manuelle et la validation automatique à la demande.
 */
public class ValidationAvanceService {

    private final AvanceRepository avances;
    private final OperationYangoService operationsYango;
    private final AuditRepository audit;
    private final Clock horloge;

    public ValidationAvanceService(AvanceRepository avances, OperationYangoService operationsYango,
                                   AuditRepository audit, Clock horloge) {
        this.avances = avances;
        this.operationsYango = operationsYango;
        this.audit = audit;
        this.horloge = horloge;
    }

    public Avance validerEtRecharger(Avance avance, FicheChauffeur chauffeur, String par) {
        avance.statut().verifierTransition(StatutAvance.VALIDEE).verifierTransition(StatutAvance.RECHARGE_EN_COURS);
        if (chauffeur.yangoDriverId() == null) {
            throw new ExceptionMetier("PROFIL_YANGO_ABSENT", "Le chauffeur n'a pas de profil Yango");
        }
        var operation = operationsYango.planifierEcriture(TypeOperationYango.TOPUP, chauffeur.id(),
                avance.id().toString(),
                EcritureSoldeYango.recharge(chauffeur.yangoDriverId(), avance.montant(), "Avance de recharge partenaire"),
                par);
        avances.mettreAJour(avance.id(), Map.of("statut", StatutAvance.RECHARGE_EN_COURS.name(), "valide_par", par,
                "valide_le", horloge.instant(), "operation_yango_id", operation));
        audit.tracer(par, "AVANCE_VALIDEE", "avance:" + avance.id(), Map.of("statut", avance.statut()),
                Map.of("statut", StatutAvance.RECHARGE_EN_COURS, "operationYango", operation));
        return avances.findById(avance.id()).orElseThrow();
    }
}
