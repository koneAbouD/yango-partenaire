package ci.tmk.partenaire.application.domain.prospection;

import java.util.EnumSet;
import java.util.Set;

public enum TypeDocument {
    PERMIS,
    PIECE_IDENTITE,
    PHOTO_CHAUFFEUR,
    VEHICULE;

    /** Pièces exigées avant validation d'un dossier. */
    public static final Set<TypeDocument> OBLIGATOIRES = EnumSet.of(PERMIS, PIECE_IDENTITE, PHOTO_CHAUFFEUR);
}
