package ci.tmk.partenaire.application.usecases.fidelite;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.RecompenseRepository;
import ci.tmk.partenaire.application.services.RecompenseService;
import org.springframework.transaction.annotation.Transactional;

/** Suivi et validation des récompenses au-delà du seuil de versement automatique. */
public class GererRecompensesUseCase {

    private final RecompenseRepository recompenses;
    private final RecompenseService service;
    private final AuditRepository audit;

    public GererRecompensesUseCase(RecompenseRepository recompenses, RecompenseService service, AuditRepository audit) {
        this.recompenses = recompenses;
        this.service = service;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Recompense> rechercher(StatutRecompense statut, UUID chauffeurId) {
        return recompenses.rechercher(statut, chauffeurId, 200);
    }

    /** Valide (le versement est planifié aussitôt) ou refuse (le budget est rendu) une récompense en attente. */
    @Transactional
    public Recompense decider(UUID id, boolean accepter, String motif, String par) {
        Recompense r = recompenses.verrouiller(id).orElseThrow(() -> new RessourceIntrouvableException("Récompense", id));
        if (r.statut() != StatutRecompense.EN_ATTENTE) {
            throw new ExceptionMetier("RECOMPENSE_DEJA_TRAITEE", "La récompense est au statut " + r.statut());
        }
        if (accepter) {
            recompenses.changerStatut(id, StatutRecompense.VALIDEE, par, motif);
            service.planifierVersement(r);
        } else {
            if (motif == null || motif.isBlank()) {
                throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Le motif du refus est obligatoire");
            }
            recompenses.changerStatut(id, StatutRecompense.REFUSEE, par, motif);
            service.liberer(r);
        }
        audit.tracer(par, accepter ? "RECOMPENSE_VALIDEE" : "RECOMPENSE_REFUSEE", "recompense:" + id,
                Map.of("statut", r.statut()), Map.of("motif", motif == null ? "" : motif));
        return recompenses.findById(id).orElseThrow();
    }

    /** Suite des versements BONUS et REFERAL. */
    @Transactional
    public void surOperationTerminee(OperationYangoTerminee evenement) {
        if (evenement.type() == TypeOperationYango.BONUS || evenement.type() == TypeOperationYango.REFERAL) {
            service.surVersementTermine(evenement);
        }
    }
}
