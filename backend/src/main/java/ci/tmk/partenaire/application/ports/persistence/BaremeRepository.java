package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;

import ci.tmk.partenaire.application.domain.prospection.BaremeProspection;

public interface BaremeRepository {

    /** Barème en vigueur à une date (le plus récent dont {@code actif_depuis} est antérieur). */
    BaremeProspection enVigueurA(Instant date);

    List<BaremeProspection> findAll();
}
