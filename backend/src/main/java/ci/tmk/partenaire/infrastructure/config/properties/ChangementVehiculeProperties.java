package ci.tmk.partenaire.infrastructure.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code changement-vehicule} : plafond des changements de véhicule faits par le chauffeur sur 24 h (ADR 0016). */
@ConfigurationProperties(prefix = "changement-vehicule")
public record ChangementVehiculeProperties(@DefaultValue("5") int changementsParJour) {
}
