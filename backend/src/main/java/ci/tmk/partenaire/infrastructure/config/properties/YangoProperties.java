package ci.tmk.partenaire.infrastructure.config.properties;

import java.time.Duration;
import java.util.List;

import ci.tmk.partenaire.application.domain.yango.ParametresOutbox;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration Yango. Les secrets ({@code client-id}, {@code api-key}) viennent exclusivement de
 * variables d'environnement (section 3.1).
 */
@Validated
@ConfigurationProperties(prefix = "yango")
public record YangoProperties(
        @NotBlank String baseUrl,
        String clientId,
        String apiKey,
        @NotBlank String parkId,
        @DefaultValue("API") Mode mode,
        @DefaultValue("fr") String langue,
        @DefaultValue("5s") Duration timeoutConnexion,
        @DefaultValue("20s") Duration timeoutLecture,
        @DefaultValue Retry retry,
        @DefaultValue Outbox outbox,
        @DefaultValue Synchronisation synchronisation) {

    public enum Mode {
        /** Écritures envoyées par l'API. */
        API,
        /** Repli : le gestionnaire saisit l'opération dans le Control room puis la confirme. */
        MANUEL
    }

    public record Retry(
            @DefaultValue("3") int maxTentatives,
            @DefaultValue("500ms") Duration attenteInitiale,
            @DefaultValue("2.0") double multiplicateur,
            @DefaultValue("0.5") double facteurAleatoire) {
    }

    /**
     * @param delaisVerification backoff du polling de statut (5 s, 15 s, 1 min, 5 min puis alerte)
     * @param delaisRenvoi       backoff des renvois après une erreur transitoire
     * @param alerteApresTentatives nombre de renvois en échec avant alerte
     */
    public record Outbox(
            @DefaultValue({"5s", "15s", "1m", "5m"}) @NotEmpty List<Duration> delaisVerification,
            @DefaultValue({"10s", "30s", "2m", "5m", "15m"}) @NotEmpty List<Duration> delaisRenvoi,
            @DefaultValue("5") int alerteApresTentatives,
            @DefaultValue("50") int tailleLot) {
    }

    /**
     * @param chevauchement marge appliquée à la fenêtre incrémentale pour ne rien manquer
     */
    public record Synchronisation(
            @DefaultValue("500") int taillePageProfils,
            @DefaultValue("5m") Duration chevauchement,
            @DefaultValue("500") int taillePageVehicules,
            @DefaultValue("true") boolean auDemarrage) {
    }

    public ParametresOutbox parametresOutbox() {
        return new ParametresOutbox(outbox.delaisVerification(), outbox.delaisRenvoi(), outbox.alerteApresTentatives(),
                outbox.tailleLot());
    }
}
