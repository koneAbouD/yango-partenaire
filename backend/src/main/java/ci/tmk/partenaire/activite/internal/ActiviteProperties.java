package ci.tmk.partenaire.activite.internal;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** @param fenetreGlissante fenêtre relue à chaque synchronisation incrémentale (section 3.2 : 3 h) */
@ConfigurationProperties(prefix = "activite")
record ActiviteProperties(@DefaultValue("3h") Duration fenetreGlissante) {
}
