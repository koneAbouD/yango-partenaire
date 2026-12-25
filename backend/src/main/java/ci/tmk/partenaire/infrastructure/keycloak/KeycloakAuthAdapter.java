package ci.tmk.partenaire.infrastructure.keycloak;

import ci.tmk.partenaire.application.domain.auth.ContenuJeton;
import java.io.IOException;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.infrastructure.config.properties.KeycloakProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Point de jetons Keycloak (ADR 0013).
 * <ul>
 *   <li>Mot de passe : client {@code partenaire-backend}, scope {@code offline_access} (session hors ligne, qui
 *   survit aux délais de session et sert au déverrouillage par code PIN le lendemain).</li>
 *   <li>Après un code OTP : échange de jetons par le compte de service {@code partenaire-admin} (impersonation,
 *   options {@code token-exchange} et {@code admin-fine-grained-authz:v1}). Keycloak 26 refuse ensuite de
 *   rafraîchir un jeton d'échange hors ligne : la session suit donc les délais du realm ; sur mobile, le
 *   déverrouillage passe par une session d'appareil propre au backend (ADR 0029).</li>
 *   <li>Rafraîchissement et déconnexion : avec le client qui a obtenu le jeton (claim {@code azp}).</li>
 * </ul>
 */
@Component
class KeycloakAuthAdapter implements KeycloakAuthPort {

    private static final Logger LOG = LoggerFactory.getLogger(KeycloakAuthAdapter.class);
    private static final String ECHANGE = "urn:ietf:params:oauth:grant-type:token-exchange";

    private final RestClient http;
    private final KeycloakProperties conf;
    private final ObjectMapper mapper;

    KeycloakAuthAdapter(@Qualifier("restClientAuthentification") RestClient http, KeycloakProperties conf,
                        ObjectMapper mapper) {
        this.http = http;
        this.conf = conf;
        this.mapper = mapper;
    }

    @Override
    public Jetons connecter(String identifiant, String motDePasse) {
        MultiValueMap<String, String> form = client(conf.clientId(), conf.clientSecret());
        form.add("grant_type", "password");
        form.add("username", identifiant);
        form.add("password", motDePasse);
        form.add("scope", "openid offline_access");
        return jetons(form, "IDENTIFIANTS_INVALIDES", "Identifiant ou mot de passe incorrect");
    }

    @Override
    public Jetons emettrePour(String keycloakUserId) {
        MultiValueMap<String, String> form = client(conf.admin().clientId(), conf.admin().clientSecret());
        form.add("grant_type", ECHANGE);
        form.add("requested_subject", keycloakUserId);
        // Pas d'« audience » : Keycloak 26.0 émettrait alors un jeton de rafraîchissement inutilisable (« Session
        // doesn't have required client »). Le jeton porte quand même les rôles et l'audience partenaire-backend.
        form.add("requested_token_type", "urn:ietf:params:oauth:token-type:refresh_token");
        return jetons(form, "COMPTE_INACTIF", "Ce compte ne peut pas se connecter pour le moment.");
    }

    @Override
    public Jetons rafraichir(String jetonRafraichissement) {
        MultiValueMap<String, String> form = clientDuJeton(jetonRafraichissement);
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", jetonRafraichissement);
        return jetons(form, "SESSION_EXPIREE", "Session expirée, reconnectez-vous.");
    }

    @Override
    public void deconnecter(String jetonRafraichissement) {
        MultiValueMap<String, String> form = clientDuJeton(jetonRafraichissement);
        form.add("refresh_token", jetonRafraichissement);
        try {
            http.post().uri(conf.urlRealm() + "/protocol/openid-connect/logout")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException e) {
            // Session déjà fermée ou expirée : la déconnexion est acquise.
            LOG.debug("Déconnexion Keycloak : {}", e.getStatusCode());
        } catch (RestClientException e) {
            throw new ServiceAuthentificationIndisponibleException("Service de connexion indisponible", e);
        }
    }

    @Override
    public ContenuJeton contenu(String jeton) {
        try {
            String[] parties = jeton == null ? new String[0] : jeton.split("\\.");
            if (parties.length != 3) {
                return ContenuJeton.VIDE;
            }
            JsonNode charge = mapper.readTree(Base64.getUrlDecoder().decode(parties[1]));
            Set<String> roles = new HashSet<>();
            charge.path("resource_access").path(conf.clientId()).path("roles").forEach(r -> roles.add(r.asText()));
            String telephone = charge.path("telephone").asText("");
            return new ContenuJeton(telephone.isBlank()
                    ? Telephones.normaliserIvoirien(charge.path("preferred_username").asText(null)) : telephone,
                    roles, charge.path("azp").asText(null),
                    charge.hasNonNull("iat") ? Instant.ofEpochSecond(charge.get("iat").asLong()) : null);
        } catch (IOException | IllegalArgumentException e) {
            return ContenuJeton.VIDE;
        }
    }

    private Jetons jetons(MultiValueMap<String, String> form, String codeRefus, String messageRefus) {
        JsonNode corps;
        try {
            corps = http.post().uri(conf.urlRealm() + "/protocol/openid-connect/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        } catch (HttpClientErrorException e) {
            LOG.info("Keycloak refuse la demande de jetons ({}) : {}", e.getStatusCode(), erreur(e));
            throw new AuthentificationRefuseeException(codeRefus, messageRefus);
        } catch (RestClientException e) {
            throw new ServiceAuthentificationIndisponibleException("Service de connexion indisponible", e);
        }
        if (corps == null || !corps.hasNonNull("access_token")) {
            throw new ServiceAuthentificationIndisponibleException("Réponse Keycloak sans jeton", null);
        }
        return new Jetons(corps.get("access_token").asText(), corps.path("refresh_token").asText(null),
                duree(corps, "expires_in"), duree(corps, "refresh_expires_in"));
    }

    /** Client qui a obtenu le jeton : Keycloak refuse qu'un autre client le rafraîchisse ou le révoque. */
    private MultiValueMap<String, String> clientDuJeton(String jeton) {
        String azp = null;
        try {
            String[] parties = jeton.split("\\.");
            if (parties.length == 3) {
                azp = mapper.readTree(Base64.getUrlDecoder().decode(parties[1])).path("azp").asText(null);
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new AuthentificationRefuseeException("SESSION_EXPIREE", "Session expirée, reconnectez-vous.");
        }
        return conf.admin().clientId().equals(azp)
                ? client(conf.admin().clientId(), conf.admin().clientSecret())
                : client(conf.clientId(), conf.clientSecret());
    }

    private static MultiValueMap<String, String> client(String id, String secret) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", id);
        form.add("client_secret", secret);
        return form;
    }

    private static Long duree(JsonNode corps, String champ) {
        return corps.hasNonNull(champ) ? corps.get(champ).asLong() : null;
    }

    private String erreur(HttpClientErrorException e) {
        try {
            Map<?, ?> corps = mapper.readValue(e.getResponseBodyAsByteArray(), Map.class);
            return corps.get("error") + " " + corps.get("error_description");
        } catch (IOException | RuntimeException ignore) {
            return e.getStatusText();
        }
    }
}
