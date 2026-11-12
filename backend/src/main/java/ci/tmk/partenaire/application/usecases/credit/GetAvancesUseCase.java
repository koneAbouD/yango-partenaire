package ci.tmk.partenaire.application.usecases.credit;

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import org.springframework.transaction.annotation.Transactional;

public class GetAvancesUseCase {

    private final AvanceRepository avances;

    public GetAvancesUseCase(AvanceRepository avances) {
        this.avances = avances;
    }

    @Transactional(readOnly = true)
    public Avance parId(UUID avanceId) {
        return avances.findById(avanceId).orElseThrow(() -> new RessourceIntrouvableException("Avance", avanceId));
    }

    /** Filtres facultatifs ({@code null} = pas de filtre). */
    @Transactional(readOnly = true)
    public List<Avance> rechercher(UUID chauffeurId, StatutAvance statut, int limite) {
        return avances.rechercher(chauffeurId, statut, Math.min(Math.max(limite, 1), 500));
    }
}
