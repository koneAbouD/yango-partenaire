package ci.tmk.partenaire.activite;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ActiviteService {

    /** Journées d'activité entre deux dates incluses. */
    List<ActiviteJour> activite(UUID chauffeurId, LocalDate du, LocalDate au);

    /** Cumul sur la période (chauffeur et date du résultat = premier jour). */
    ActiviteJour cumul(UUID chauffeurId, LocalDate du, LocalDate au);
}
