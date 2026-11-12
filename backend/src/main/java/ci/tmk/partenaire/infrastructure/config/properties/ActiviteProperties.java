package ci.tmk.partenaire.infrastructure.config.properties;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** @param fenetreGlissante fenêtre relue à chaque synchronisation incrémentale (section 3.2 : 3 h) */
@ConfigurationProperties(prefix = "activite")
public record ActiviteProperties(@DefaultValue("3h") Duration fenetreGlissante) {
}
