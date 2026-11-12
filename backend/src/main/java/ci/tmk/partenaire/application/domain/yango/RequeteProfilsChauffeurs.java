package ci.tmk.partenaire.application.domain.yango;

import java.time.OffsetDateTime;

/**
 * @param majDepuis borne basse sur {@code updated_at} (synchronisation incrémentale) ; {@code null} = complète
 */
public record RequeteProfilsChauffeurs(OffsetDateTime majDepuis, int limit, int offset) {
}
