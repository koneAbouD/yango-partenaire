package ci.tmk.partenaire.application.domain.common;

import java.time.ZoneId;

public final class Horaires {

    /** Fuseau horaire métier (section 1) : toutes les dates « du jour » sont calculées à Abidjan. */
    public static final ZoneId FUSEAU_METIER = ZoneId.of("Africa/Abidjan");

    private Horaires() {
    }
}
