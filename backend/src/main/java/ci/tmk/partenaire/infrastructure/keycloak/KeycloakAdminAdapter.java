package ci.tmk.partenaire.infrastructure.keycloak;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.ports.auth.KeycloakAdminPort;
import ci.tmk.partenaire.infrastructure.config.properties.KeycloakProperties;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** API d'administration Keycloak avec le compte de service {@code partenaire-admin} (jeton mis en cache). */
@Component
class KeycloakAdminAdapter implements KeycloakAdminPort {

    private static final Logger LOG = LoggerFactory.getLogger(KeycloakAdminAdapter.class);

    private final RestClient http;
    private final KeycloakProperties conf;
    private final Clock horloge;
    private String jeton;
    private Instant jetonExpireLe = Instant.EPOCH;

    KeycloakAdminAdapter(@Qualifier("restClientAuthentification") RestClient http, KeycloakProperties conf,
                         Clock horloge) {
        this.http = http;
        this.conf = conf;
        this.horloge = horloge;
    }

    @Override
    public Optional<String> idParNomUtilisateur(String nomUtilisateur) {
        JsonNode liste = appeler(() -> http.get()
                .uri(conf.urlAdmin() + "/users?exact=true&username={u}", nomUtilisateur)
                .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class));
        return liste == null || liste.isEmpty() ? Optional.empty() : Optional.of(liste.get(0).get("id").asText());
    }

    @Override
    public String creerCompteMobile(String telephone, String prenom, String nom) {
        Map<String, Object> utilisateur = Map.of(
                "username", telephone,
                "enabled", true,
                "firstName", prenom == null ? "" : prenom,
                "lastName", nom == null ? "" : nom,
                "attributes", Map.of("telephone", List.of(telephone)),
                "requiredActions", List.of());
        appeler(() -> http.post().uri(conf.urlAdmin() + "/users")
                .header(HttpHeaders.AUTHORIZATION, autorisation())
                .contentType(MediaType.APPLICATION_JSON).body(utilisateur).retrieve().toBodilessEntity());
        LOG.info("Compte Keycloak créé pour le numéro {}", telephone.substring(0, Math.min(telephone.length(), 6)) + "…");
        return idParNomUtilisateur(telephone).orElseThrow(
                () -> new ServiceAuthentificationIndisponibleException("Compte Keycloak introuvable après création", null));
    }

    @Override
    public void attribuerRoles(String keycloakUserId, Collection<String> roles) {
        String url = conf.urlAdmin() + "/users/" + keycloakUserId + "/role-mappings/realm";
        JsonNode actuels = appeler(() -> http.get().uri(url)
                .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class));
        Set<String> deja = actuels == null ? Set.of() : StreamSupport.stream(actuels.spliterator(), false)
                .map(r -> r.get("name").asText()).collect(Collectors.toSet());
        List<JsonNode> manquants = roles.stream().filter(r -> !deja.contains(r))
                .map(r -> appeler(() -> http.get().uri(conf.urlAdmin() + "/roles/{r}", r)
                        .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class)))
                .toList();
        if (!manquants.isEmpty()) {
            appeler(() -> http.post().uri(url).header(HttpHeaders.AUTHORIZATION, autorisation())
                    .contentType(MediaType.APPLICATION_JSON).body(manquants).retrieve().toBodilessEntity());
        }
    }

    @Override
    public void definirMotDePasse(String keycloakUserId, String motDePasse) {
        try {
            http.put().uri(conf.urlAdmin() + "/users/" + keycloakUserId + "/reset-password")
                    .header(HttpHeaders.AUTHORIZATION, autorisation()).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("type", "password", "value", motDePasse, "temporary", false))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new ExceptionMetier("MOT_DE_PASSE_REFUSE",
                        "Mot de passe refusé : au moins 10 caractères, différent du numéro de téléphone.");
            }
            throw new ServiceAuthentificationIndisponibleException("Service de connexion indisponible", e);
        } catch (RestClientException e) {
            throw new ServiceAuthentificationIndisponibleException("Service de connexion indisponible", e);
        }
    }

    @Override
    public void envoyerReinitialisation(String email) {
        JsonNode liste = appeler(() -> http.get().uri(conf.urlAdmin() + "/users?exact=true&email={e}", email)
                .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class));
        if (liste == null || liste.isEmpty()) {
            return;
        }
        String id = liste.get(0).get("id").asText();
        try {
            http.put().uri(conf.urlAdmin() + "/users/" + id + "/execute-actions-email")
                    .header(HttpHeaders.AUTHORIZATION, autorisation()).contentType(MediaType.APPLICATION_JSON)
                    .body(List.of("UPDATE_PASSWORD")).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            // Réponse neutre pour l'utilisateur ; l'échec (serveur de courriel non configuré…) reste visible ici.
            LOG.warn("Courriel de réinitialisation non envoyé : {}", e.getMessage());
        }
    }

    private synchronized String autorisation() {
        if (jeton == null || horloge.instant().isAfter(jetonExpireLe)) {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", conf.admin().clientId());
            form.add("client_secret", conf.admin().clientSecret());
            JsonNode corps;
            try {
                corps = http.post().uri(conf.urlRealm() + "/protocol/openid-connect/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
            } catch (RestClientException e) {
                throw new ServiceAuthentificationIndisponibleException("Compte de service Keycloak refusé", e);
            }
            jeton = corps.get("access_token").asText();
            jetonExpireLe = horloge.instant().plusSeconds(Math.max(corps.path("expires_in").asLong(60) - 30, 5));
        }
        return "Bearer " + jeton;
    }

    private <T> T appeler(java.util.function.Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RestClientException e) {
            throw new ServiceAuthentificationIndisponibleException("Service de connexion indisponible", e);
        }
    }
}
