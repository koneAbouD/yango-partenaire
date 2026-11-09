package ci.tmk.keycloak.otp;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Passerelle SMS HTTP générique : {@code POST <url>} avec un corps JSON {@code {"to","from","text"}} et un
 * jeton Bearer. À adapter au contrat du fournisseur retenu.
 */
class EnvoyeurSmsHttp implements EnvoyeurSms {

    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private final String url;
    private final String jeton;
    private final String expediteur;

    EnvoyeurSmsHttp(String url, String jeton, String expediteur) {
        this.url = url;
        this.jeton = jeton;
        this.expediteur = expediteur;
    }

    @Override
    public void envoyer(String telephone, String message) {
        String corps = "{\"to\":\"%s\",\"from\":\"%s\",\"text\":\"%s\"}"
                .formatted(json(telephone), json(expediteur), json(message));
        HttpRequest requete = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + jeton)
                .POST(HttpRequest.BodyPublishers.ofString(corps))
                .build();
        try {
            HttpResponse<Void> reponse = CLIENT.send(requete, HttpResponse.BodyHandlers.discarding());
            if (reponse.statusCode() >= 300) {
                throw new IllegalStateException("Passerelle SMS : HTTP " + reponse.statusCode());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Passerelle SMS injoignable", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Envoi SMS interrompu", e);
        }
    }

    private static String json(String valeur) {
        return valeur == null ? "" : valeur.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
