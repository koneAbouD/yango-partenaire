package ci.tmk.partenaire.application.usecases.activite;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.activite.ActiviteJour;
import ci.tmk.partenaire.application.ports.persistence.ActiviteRepository;
import org.springframework.transaction.annotation.Transactional;

public class GetActiviteUseCase {

    private final ActiviteRepository activite;

    public GetActiviteUseCase(ActiviteRepository activite) {
        this.activite = activite;
    }

    /** Journées d'activité entre deux dates incluses. */
    @Transactional(readOnly = true)
    public List<ActiviteJour> parJour(UUID chauffeurId, LocalDate du, LocalDate au) {
        return activite.activite(chauffeurId, du, au);
    }

    /** Cumul sur la période (chauffeur et date du résultat = premier jour). */
    @Transactional(readOnly = true)
    public ActiviteJour cumul(UUID chauffeurId, LocalDate du, LocalDate au) {
        return activite.cumul(chauffeurId, du, au);
    }
}
