package ci.tmk.partenaire.application.domain.yango;

import java.time.OffsetDateTime;

/**
 * @param majDepuis borne basse sur {@code updated_at} (synchronisation incrémentale) ; {@code null} = complète
 * @param texte     recherche en texte intégral de la Fleet API (un numéro de téléphone, par exemple) ;
 *                  {@code null} = aucun filtre
 */
public record RequeteProfilsChauffeurs(OffsetDateTime majDepuis, int limit, int offset, String texte) {

    public RequeteProfilsChauffeurs(OffsetDateTime majDepuis, int limit, int offset) {
        this(majDepuis, limit, offset, null);
    }
}
