package ci.tmk.partenaire.infrastructure.keycloak;

import java.net.URI;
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
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import org.springframework.web.util.UriComponentsBuilder;

/** API d'administration Keycloak avec le compte de service {@code partenaire-admin} (jeton mis en cache). */
@Component
class KeycloakAdminAdapter implements KeycloakAdminPort {

    private static final Logger LOG = LoggerFactory.getLogger(KeycloakAdminAdapter.class);

    private final RestClient http;
    private final KeycloakProperties conf;
    private final Clock horloge;
    private String jeton;
    private volatile String idClient;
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
                .uri(recherche("username", nomUtilisateur))
                .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class));
        return liste == null || liste.isEmpty() ? Optional.empty() : Optional.of(liste.get(0).get("id").asText());
    }

    /** Domaine des courriels synthétiques, celui de VTC Manager : sans courriel, Keycloak refuse la connexion. */
    static final String DOMAINE_COURRIEL = "@chauffeur.tmk.local";

    /** Prénom posé quand on n'en connaît pas (Keycloak l'exige) : neutre, chauffeur comme prospecteur. */
    static final String PRENOM_PAR_DEFAUT = "Partenaire";

    /** Prénoms par défaut reconnus, dont « Chauffeur » des comptes créés avant que les prospecteurs aient un prénom. */
    private static final Set<String> PRENOMS_PAR_DEFAUT = Set.of(PRENOM_PAR_DEFAUT, "Chauffeur");

    @Override
    public String creerCompteMobile(String nomUtilisateur, String prenom, String nom) {
        Map<String, Object> utilisateur = Map.of(
                "username", nomUtilisateur,
                "enabled", true,
                "firstName", prenom == null || prenom.isBlank() ? PRENOM_PAR_DEFAUT : prenom,
                "lastName", nom == null || nom.isBlank() ? nomUtilisateur : nom,
                "email", nomUtilisateur + DOMAINE_COURRIEL,
                "emailVerified", true,
                "requiredActions", List.of());
        appeler(() -> http.post().uri(conf.urlAdmin() + "/users")
                .header(HttpHeaders.AUTHORIZATION, autorisation())
                .contentType(MediaType.APPLICATION_JSON).body(utilisateur).retrieve().toBodilessEntity());
        LOG.info("Compte Keycloak créé pour le numéro {}…", nomUtilisateur.substring(0, Math.min(nomUtilisateur.length(), 5)));
        return idParNomUtilisateur(nomUtilisateur).orElseThrow(
                () -> new ServiceAuthentificationIndisponibleException("Compte Keycloak introuvable après création", null));
    }

    @Override
    public void attribuerRoles(String keycloakUserId, Collection<String> roles) {
        String client = idClient();
        String url = conf.urlAdmin() + "/users/" + keycloakUserId + "/role-mappings/clients/" + client;
        JsonNode actuels = appeler(() -> http.get().uri(url)
                .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class));
        Set<String> deja = actuels == null ? Set.of() : StreamSupport.stream(actuels.spliterator(), false)
                .map(r -> r.get("name").asText()).collect(Collectors.toSet());
        List<JsonNode> manquants = roles.stream().filter(r -> !deja.contains(r))
                .map(r -> appeler(() -> http.get().uri(conf.urlAdmin() + "/clients/" + client + "/roles/{r}", r)
                        .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class)))
                .toList();
        if (!manquants.isEmpty()) {
            appeler(() -> http.post().uri(url).header(HttpHeaders.AUTHORIZATION, autorisation())
                    .contentType(MediaType.APPLICATION_JSON).body(manquants).retrieve().toBodilessEntity());
        }
    }

    @Override
    public void corrigerNomParDefaut(String keycloakUserId, String prenom, String nom) {
        if (prenom == null || prenom.isBlank()) {
            return;
        }
        String url = conf.urlAdmin() + "/users/" + keycloakUserId;
        JsonNode utilisateur = appeler(() -> http.get().uri(url)
                .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class));
        if (!(utilisateur instanceof ObjectNode representation)
                || !PRENOMS_PAR_DEFAUT.contains(representation.path("firstName").asText(""))) {
            return;
        }
        // Représentation complète renvoyée telle quelle : seuls le prénom et le nom changent.
        representation.put("firstName", prenom);
        if (nom != null && !nom.isBlank()) {
            representation.put("lastName", nom);
        }
        appeler(() -> http.put().uri(url).header(HttpHeaders.AUTHORIZATION, autorisation())
                .contentType(MediaType.APPLICATION_JSON).body(representation).retrieve().toBodilessEntity());
        LOG.info("Prénom par défaut remplacé sur le compte Keycloak {}", keycloakUserId);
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
        JsonNode liste = appeler(() -> http.get().uri(recherche("email", email))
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

    /** Identifiant interne du client Partenaire, qui porte les rôles de l'application (lu une fois). */
    private String idClient() {
        String id = idClient;
        if (id == null) {
            JsonNode liste = appeler(() -> http.get()
                    .uri(UriComponentsBuilder.fromUriString(conf.urlAdmin() + "/clients").queryParam("clientId", "{c}")
                            .encode().buildAndExpand(conf.clientId()).toUri())
                    .header(HttpHeaders.AUTHORIZATION, autorisation()).retrieve().body(JsonNode.class));
            if (liste == null || liste.isEmpty()) {
                throw new ServiceAuthentificationIndisponibleException("Client " + conf.clientId() + " absent du realm", null);
            }
            id = idClient = liste.get(0).get("id").asText();
        }
        return id;
    }

    /**
     * Recherche exacte d'utilisateurs. La valeur est encodée strictement : un « + » laissé tel quel (numéro
     * {@code +225…}) serait lu comme une espace par Keycloak, et le compte jamais retrouvé.
     */
    private URI recherche(String critere, String valeur) {
        return UriComponentsBuilder.fromUriString(conf.urlAdmin() + "/users")
                .queryParam("exact", true).queryParam(critere, "{valeur}")
                .encode().buildAndExpand(valeur).toUri();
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
