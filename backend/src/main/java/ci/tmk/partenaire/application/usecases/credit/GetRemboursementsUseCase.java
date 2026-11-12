package ci.tmk.partenaire.application.usecases.credit;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Remboursement;
import ci.tmk.partenaire.application.ports.persistence.RemboursementRepository;
import org.springframework.transaction.annotation.Transactional;

public class GetRemboursementsUseCase {

    private final RemboursementRepository remboursements;

    public GetRemboursementsUseCase(RemboursementRepository remboursements) {
        this.remboursements = remboursements;
    }

    @Transactional(readOnly = true)
    public List<Remboursement> executer(UUID chauffeurId, int limite) {
        return remboursements.findByChauffeur(chauffeurId, Math.min(Math.max(limite, 1), 500));
    }
}
