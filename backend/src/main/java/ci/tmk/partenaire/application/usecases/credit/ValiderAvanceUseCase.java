package ci.tmk.partenaire.application.usecases.credit;

import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.ParametresCredit;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import ci.tmk.partenaire.application.services.ValidationAvanceService;
import org.springframework.transaction.annotation.Transactional;

/** Valide une avance (double validation au-dessus du second seuil) puis planifie la recharge Yango. */
public class ValiderAvanceUseCase {

    private final AvanceRepository avances;
    private final ValidationAvanceService validation;
    private final PolitiqueCreditService politique;
    private final AuditRepository audit;
    private final ParametresCredit conf;

    public ValiderAvanceUseCase(AvanceRepository avances, ValidationAvanceService validation,
                                PolitiqueCreditService politique, AuditRepository audit, ParametresCredit conf) {
        this.avances = avances;
        this.validation = validation;
        this.politique = politique;
        this.audit = audit;
        this.conf = conf;
    }

    @Transactional
    public Avance executer(UUID avanceId, String par) {
        Avance avance = avances.findByIdPourMiseAJour(avanceId)
                .orElseThrow(() -> new RessourceIntrouvableException("Avance", avanceId));
        if (avance.statut() != StatutAvance.DEMANDEE) {
            throw new ExceptionMetier("AVANCE_NON_VALIDABLE",
                    "L'avance n'est pas en attente de validation (" + avance.statut() + ")");
        }
        if (avance.montant() > conf.seuilDoubleValidation()) {
            if (avance.premiereValidationPar() == null) {
                avances.mettreAJour(avanceId, Map.of("premiere_validation_par", par));
                audit.tracer(par, "AVANCE_PREMIERE_VALIDATION", "avance:" + avanceId, null,
                        Map.of("montant", avance.montant()));
                return avances.findById(avanceId).orElseThrow();
            }
            if (avance.premiereValidationPar().equals(par)) {
                throw new ExceptionMetier("DOUBLE_VALIDATION_REQUISE",
                        "Au-delà de " + conf.seuilDoubleValidation() + " FCFA, un second gestionnaire doit valider");
            }
        }
        return validation.validerEtRecharger(avance, politique.chauffeur(avance.chauffeurId()), par);
    }
}
