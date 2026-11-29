package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.Instant;
import java.util.UUID;

/**
 * Un événement de l'historique d'un véhicule, vu du véhicule (ADR 0031) : un chauffeur l'a pris ou l'a quitté.
 *
 * @param chauffeur « Prénom Nom » du chauffeur
 */
public record AffectationVehicule(Instant date, UUID chauffeurId, String chauffeur, Evenement evenement,
                                  ChangementVehicule.Origine origine) {

    public enum Evenement { PRIS, QUITTE }
}
