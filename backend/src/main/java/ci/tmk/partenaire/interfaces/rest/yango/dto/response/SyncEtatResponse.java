package ci.tmk.partenaire.interfaces.rest.yango.dto.response;

import java.time.Instant;

public record SyncEtatResponse(String flux, Instant fenetreDebut, Instant fenetreFin, Instant dernierSucces,
                               String derniereErreur, Instant derniereErreurLe) {
}
