package ci.tmk.partenaire.application.usecases.credit;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.credit.Remboursement;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.RemboursementRepository;
import ci.tmk.partenaire.application.services.EncaissementService;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import org.springframework.transaction.annotation.Transactional;

/** Remboursement en espèces encaissé par un gestionnaire, imputé en FIFO. */
public class RembourserEnEspecesUseCase {

    private final RemboursementRepository remboursements;
    private final EncaissementService encaissements;
    private final PolitiqueCreditService politique;
    private final AuditRepository audit;

    public RembourserEnEspecesUseCase(RemboursementRepository remboursements, EncaissementService encaissements,
                                      PolitiqueCreditService politique, AuditRepository audit) {
        this.remboursements = remboursements;
        this.encaissements = encaissements;
        this.politique = politique;
        this.audit = audit;
    }

    @Transactional
    public Remboursement executer(UUID chauffeurId, long montant, String reference, String par, String cleIdempotence) {
        Optional<Remboursement> existant = cleIdempotence == null ? Optional.empty()
                : remboursements.findByCleIdempotence(cleIdempotence);
        if (existant.isPresent()) {
            return existant.get();
        }
        politique.chauffeur(chauffeurId);
        Remboursement remboursement = encaissements.encaisser(chauffeurId, montant, CanalRemboursement.ESPECES,
                reference, par, Comptes.caisse(par), null, cleIdempotence, false);
        audit.tracer(par, "REMBOURSEMENT_ESPECES", "remboursement:" + remboursement.id(), null,
                Map.of("chauffeur", chauffeurId, "montant", montant));
        return remboursement;
    }
}
