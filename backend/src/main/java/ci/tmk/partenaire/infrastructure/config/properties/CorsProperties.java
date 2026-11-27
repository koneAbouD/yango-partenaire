package ci.tmk.partenaire.infrastructure.config.properties;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Origines navigateur autorisées à appeler l'API, comme VTC Manager. Les applications natives n'envoient pas
 * d'en-tête {@code Origin} et le back-office est servi sur la même origine que l'API derrière Nginx : la liste est
 * vide par défaut. Le profil {@code dev} ouvre {@code localhost} pour le back-office lancé par
 * {@code flutter run -d chrome}.
 *
 * @param originesAutorisees motifs d'origine ({@code http://localhost:[*]}), séparés par des virgules
 */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> originesAutorisees) {

    public CorsProperties {
        originesAutorisees = originesAutorisees == null ? List.of()
                : originesAutorisees.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
    }
}
