package ci.tmk.partenaire.application.domain.yango;

/** Demande de synchronisation forcée par un administrateur. */
public record SynchronisationDemandee(FluxSync flux, boolean complete, String demandeePar) {
}
