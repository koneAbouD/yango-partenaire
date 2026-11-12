package ci.tmk.partenaire.application.domain.yango;

import java.time.Instant;

public record SyncEtat(
        FluxSync flux,
        String curseur,
        Instant fenetreDebut,
        Instant fenetreFin,
        Instant dernierSucces,
        String derniereErreur,
        Instant derniereErreurLe) {

    public static SyncEtat vierge(FluxSync flux) {
        return new SyncEtat(flux, null, null, null, null, null, null);
    }
}
