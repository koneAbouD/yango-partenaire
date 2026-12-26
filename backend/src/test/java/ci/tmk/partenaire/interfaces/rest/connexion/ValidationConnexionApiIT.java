package ci.tmk.partenaire.interfaces.rest.connexion;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.TestIntegration;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Facteur de possession (ADR 0017) : sur un nouveau téléphone, la connexion attend la validation du prospecteur qui
 * a inscrit le chauffeur, du superviseur d'un prospecteur, sinon de la gestion.
 */
@AutoConfigureMockMvc
class ValidationConnexionApiIT extends TestIntegration {

    private static final String JETONS = "/realms/vtc-manager/protocol/openid-connect/token";
    private static final String ADMIN = "/admin/realms/vtc-manager";
    private static final String CLIENT = "uuid-partenaire-backend";

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private UUID prospecteur;
    private String telephoneProspecteur;

    @BeforeEach
    void keycloak() {
        String charge = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"azp\": \"partenaire-admin\", \"sub\": \"kc-1\"}".getBytes());
        String jwt = "eyJhbGciOiJub25lIn0." + charge + ".signature";
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=client_credentials"))
                .willReturn(okJson("{\"access_token\": \"jeton-admin\", \"expires_in\": 300}")));
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("token-exchange")).willReturn(okJson(
                "{\"access_token\": \"" + jwt + "\", \"refresh_token\": \"" + jwt + "\", \"expires_in\": 300}")));
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/clients")).withQueryParam("clientId", equalTo("partenaire-backend"))
                .willReturn(okJson("[{\"id\": \"" + CLIENT + "\"}]")));
        YANGO.stubFor(get(urlPathMatching(ADMIN + "/users/.*/role-mappings/clients/" + CLIENT)).willReturn(okJson("[]")));
        YANGO.stubFor(post(urlPathMatching(ADMIN + "/users/.*/role-mappings/clients/" + CLIENT))
                .willReturn(aResponse().withStatus(204)));
        YANGO.stubFor(get(urlPathMatching(ADMIN + "/clients/" + CLIENT + "/roles/.*"))
                .willReturn(okJson("{\"id\": \"r\", \"name\": \"ROLE\"}")));
        prospecteur = UUID.randomUUID();
        telephoneProspecteur = numero("05");
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone) VALUES (:id, 'Inza Bamba', :t)")
                .param("id", prospecteur).param("t", telephoneProspecteur).update();
    }

    private static String numero(String prefixe) {
        return "+225" + prefixe + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
    }

    /** Chauffeur au compte Keycloak déjà lié ; inscrit par [inscripteur] s'il est donné. */
    private String chauffeur(UUID inscripteur) {
        UUID id = Donnees.chauffeur(jdbc, "BRONZE");
        String telephone = Donnees.telephone(jdbc, id);
        jdbc.sql("UPDATE chauffeur SET prospecteur_id = :p WHERE id = :id").param("p", inscripteur).param("id", id)
                .update();
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", telephone).param("k", "kc-" + id).update();
        return telephone;
    }

    private ResultActions connecter(String telephone, String appareil) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON)
                .content("{\"telephone\": \"" + telephone + "\", \"appareilId\": \"" + appareil + "\", "
                        + "\"appareil\": \"Android\"}"));
    }

    private ResultActions suivre(String demande, String jeton) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/demandes/" + demande + "/suivi")
                .contentType(MediaType.APPLICATION_JSON).content("{\"jetonSuivi\": \"" + jeton + "\"}"));
    }

    private JsonNode corps(ResultActions resultat) throws Exception {
        return mapper.readTree(resultat.andReturn().getResponse().getContentAsString());
    }

    private static JwtRequestPostProcessor prospecteurConnecte(String telephone) {
        return jwt().jwt(j -> j.claim("preferred_username", telephone).claim("telephone", telephone))
                .authorities(new SimpleGrantedAuthority("ROLE_PROSPECTEUR"));
    }

    private static JwtRequestPostProcessor gestionnaire() {
        return jwt().jwt(j -> j.claim("preferred_username", "gestionnaire.a"))
                .authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"));
    }

    @Test
    void nouveauTelephoneValideParLeProspecteurInscripteurPuisConnexionDirecte() throws Exception {
        String telephone = chauffeur(prospecteur);

        JsonNode demande = corps(connecter(telephone, "tel-neuf").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.valideur").value("PROSPECTEUR"))
                .andExpect(jsonPath("$.nomValideur").value("Inza Bamba")));
        String id = demande.get("demandeId").asText();
        String jeton = demande.get("jetonSuivi").asText();
        suivre(id, jeton).andExpect(status().isAccepted()).andExpect(jsonPath("$.jetonSuivi").doesNotExist());
        assertThat(connexionsNotifiees(telephone)).isZero();

        // Le prospecteur voit la demande ; un autre prospecteur ne la voit pas et ne peut pas la décider.
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/demandes-connexion")
                        .with(prospecteurConnecte(telephoneProspecteur)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nom").value("Awa Koné"))
                .andExpect(jsonPath("$[0].role").value("CHAUFFEUR"))
                .andExpect(jsonPath("$[0].appareil").value("Android"));
        String autre = numero("05");
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone) VALUES (:id, 'Autre', :t)")
                .param("id", UUID.randomUUID()).param("t", autre).update();
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/demandes-connexion")
                        .with(prospecteurConnecte(autre)))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs/me/demandes-connexion/" + id + "/acceptation")
                        .with(prospecteurConnecte(autre)))
                .andExpect(status().isNotFound());

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs/me/demandes-connexion/" + id + "/acceptation")
                        .with(prospecteurConnecte(telephoneProspecteur)))
                .andExpect(status().isNoContent());

        // La session s'ouvre une seule fois, et le téléphone devient connu.
        suivre(id, jeton).andExpect(status().isOk()).andExpect(jsonPath("$.jetonAcces").isNotEmpty());
        suivre(id, jeton).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("DEMANDE_UTILISEE"));
        connecter(telephone, "tel-neuf").andExpect(status().isOk()).andExpect(jsonPath("$.jetonAcces").isNotEmpty());
        // Le chauffeur est prévenu de chaque ouverture de session (ADR 0018) : la validée, puis la directe.
        assertThat(connexionsNotifiees(telephone)).isEqualTo(2);
        // Un autre téléphone repart en validation.
        connecter(telephone, "tel-autre").andExpect(status().isAccepted());
        assertThat(connexionsNotifiees(telephone)).isEqualTo(2);
    }

    private int connexionsNotifiees(String telephone) {
        return jdbc.sql("""
                        SELECT count(*) FROM notification n JOIN chauffeur c ON c.id::text = n.destinataire_id
                         WHERE c.telephone = :t AND n.gabarit = 'CONNEXION_NOUVELLE' AND n.canal = 'PUSH'
                        """).param("t", telephone).query(Integer.class).single();
    }

    @Test
    void sansProspecteurLaGestionValideEtEstAlertee() throws Exception {
        String telephone = chauffeur(null);

        JsonNode demande = corps(connecter(telephone, "tel-1").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.valideur").value("GESTION"))
                .andExpect(jsonPath("$.nomValideur").doesNotExist()));
        String id = demande.get("demandeId").asText();
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE gabarit = 'CONNEXION_A_VALIDER' AND reference = :r")
                .param("r", id).query(Integer.class).single()).isPositive();

        mvc.perform(MockMvcRequestBuilders.get("/api/v1/demandes-connexion").with(gestionnaire()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].telephone").value(org.hamcrest.Matchers.hasItem(
                        org.hamcrest.Matchers.startsWith("•"))));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/demandes-connexion/" + id + "/refus").with(gestionnaire()))
                .andExpect(status().isNoContent());

        suivre(id, demande.get("jetonSuivi").asText()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CONNEXION_REFUSEE"));
        // Sans le bon jeton de suivi, rien ne fuit.
        suivre(id, "faux-jeton").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("DEMANDE_INCONNUE"));
    }

    @Test
    void prospecteurValideParSonSuperviseurEtDemandeExpiree() throws Exception {
        String supervise = numero("01");
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone, superviseur_id) VALUES (:id, 'Awa Diallo', :t, :s)")
                .param("id", UUID.randomUUID()).param("t", supervise).param("s", prospecteur).update();
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", supervise).param("k", "kc-" + UUID.randomUUID()).update();

        JsonNode demande = corps(connecter(supervise, "tel-1").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.valideur").value("PROSPECTEUR"))
                .andExpect(jsonPath("$.nomValideur").value("Inza Bamba")));
        String id = demande.get("demandeId").asText();

        jdbc.sql("UPDATE demande_connexion SET expire_le = now() - interval '1 minute' WHERE id = :id")
                .param("id", UUID.fromString(id)).update();
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs/me/demandes-connexion/" + id + "/acceptation")
                        .with(prospecteurConnecte(telephoneProspecteur)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DEMANDE_CLOSE"));
        suivre(id, demande.get("jetonSuivi").asText()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("DEMANDE_EXPIREE"));
    }

    private static JwtRequestPostProcessor administrateur() {
        return jwt().jwt(j -> j.claim("preferred_username", "admin.a"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private ResultActions codeOublie(String telephone, String appareil) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON)
                .content("{\"telephone\": \"" + telephone + "\", \"appareilId\": \"" + appareil + "\", "
                        + "\"appareil\": \"Android\", \"codeOublie\": true}"));
    }

    @Test
    void codeOublieSurUnTelephoneConnuValideParUnAdministrateurSeulement() throws Exception {
        String telephone = chauffeur(prospecteur);
        jdbc.sql("INSERT INTO appareil_connu VALUES (:t, 'tel-1', now(), 'test')").param("t", telephone).update();
        connecter(telephone, "tel-1").andExpect(status().isOk());

        // Inscrit par un prospecteur, mais ce n'est pas lui qui valide un code oublié.
        JsonNode demande = corps(codeOublie(telephone, "tel-1").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.valideur").value("GESTION"))
                .andExpect(jsonPath("$.motif").value("CODE_OUBLIE")));
        String id = demande.get("demandeId").asText();
        String jeton = demande.get("jetonSuivi").asText();
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE gabarit = 'CODE_OUBLIE_A_VALIDER' AND reference = :r")
                .param("r", id).query(Integer.class).single()).isPositive();
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/demandes-connexion")
                        .with(prospecteurConnecte(telephoneProspecteur)))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs/me/demandes-connexion/" + id + "/acceptation")
                        .with(prospecteurConnecte(telephoneProspecteur)))
                .andExpect(status().isNotFound());

        // Un gestionnaire ne la voit pas et ne peut pas la décider.
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/demandes-connexion").with(gestionnaire()))
                .andExpect(jsonPath("$[?(@.id == '" + id + "')]").isEmpty());
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/demandes-connexion/" + id + "/acceptation").with(gestionnaire()))
                .andExpect(status().isNotFound());
        suivre(id, jeton).andExpect(status().isAccepted());

        mvc.perform(MockMvcRequestBuilders.get("/api/v1/demandes-connexion").with(administrateur()))
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].motif").value(org.hamcrest.Matchers.hasItem("CODE_OUBLIE")));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/demandes-connexion/" + id + "/acceptation").with(administrateur()))
                .andExpect(status().isNoContent());
        suivre(id, jeton).andExpect(status().isOk()).andExpect(jsonPath("$.jetonAcces").isNotEmpty());
        connecter(telephone, "tel-1").andExpect(status().isOk());
    }

    @Test
    void codeOublieRefuseLeTelephoneNEstPlusAutorise() throws Exception {
        String telephone = chauffeur(null);
        jdbc.sql("INSERT INTO appareil_connu VALUES (:t, 'tel-1', now(), 'test')").param("t", telephone).update();

        JsonNode demande = corps(codeOublie(telephone, "tel-1").andExpect(status().isAccepted()));
        String id = demande.get("demandeId").asText();
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/demandes-connexion/" + id + "/refus").with(administrateur()))
                .andExpect(status().isNoContent());

        suivre(id, demande.get("jetonSuivi").asText()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CONNEXION_REFUSEE"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("nouveau code")));
        connecter(telephone, "tel-1").andExpect(status().isAccepted());
    }

    /** Jeton d'accès du chauffeur, obtenu par la connexion par numéro à cette date. */
    private static JwtRequestPostProcessor chauffeurConnecte(String telephone, java.time.Instant emisLe) {
        return jwt().jwt(j -> j.claim("telephone", telephone).claim("preferred_username", telephone.substring(1))
                        .claim("azp", "partenaire-admin").issuedAt(emisLe).expiresAt(emisLe.plusSeconds(300)))
                .authorities(new SimpleGrantedAuthority("ROLE_CHAUFFEUR"));
    }

    private int situation(String telephone, java.time.Instant emisLe) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/moi/situation")
                .with(chauffeurConnecte(telephone, emisLe))).andReturn().getResponse().getStatus();
    }

    @Test
    void autreTelephoneFermeLAncienQuiNeRevientQuAvecLeBackOffice() throws Exception {
        String telephone = chauffeur(prospecteur);
        jdbc.sql("INSERT INTO appareil_connu VALUES (:t, 'ancien', now(), 'test')").param("t", telephone).update();
        connecter(telephone, "ancien").andExpect(status().isOk());
        java.time.Instant avant = java.time.Instant.now().minusSeconds(5);
        assertThat(situation(telephone, avant)).isEqualTo(200);

        // Nouveau téléphone, validé comme d'habitude par le prospecteur.
        JsonNode demande = corps(connecter(telephone, "neuf").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.motif").value("NOUVEAU_TELEPHONE")));
        assertThat(situation(telephone, avant)).as("tant que rien n'est validé, l'ancien garde sa session").isEqualTo(200);
        String id = demande.get("demandeId").asText();
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs/me/demandes-connexion/" + id + "/acceptation")
                .with(prospecteurConnecte(telephoneProspecteur))).andExpect(status().isNoContent());
        suivre(id, demande.get("jetonSuivi").asText()).andExpect(status().isOk());

        // Les jetons de l'ancien téléphone ne valent plus rien, même encore dans leurs délais ; les nouveaux, si.
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/moi/situation").with(chauffeurConnecte(telephone, avant)))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TELEPHONE_REMPLACE"));
        assertThat(situation(telephone, java.time.Instant.now().plusSeconds(1))).isEqualTo(200);

        // Retour sur l'ancien : le numéro ne suffit pas, et ce n'est pas le prospecteur qui décide.
        JsonNode retour = corps(connecter(telephone, "ancien").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.motif").value("ANCIEN_TELEPHONE"))
                .andExpect(jsonPath("$.valideur").value("GESTION")));
        String idRetour = retour.get("demandeId").asText();
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE gabarit = 'ANCIEN_TELEPHONE_A_VALIDER' AND reference = :r")
                .param("r", idRetour).query(Integer.class).single()).isPositive();
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs/me/demandes-connexion/" + idRetour + "/acceptation")
                .with(prospecteurConnecte(telephoneProspecteur))).andExpect(status().isNotFound());
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/demandes-connexion/" + idRetour + "/acceptation")
                .with(gestionnaire())).andExpect(status().isNoContent());
        suivre(idRetour, retour.get("jetonSuivi").asText()).andExpect(status().isOk());

        // Et l'autre téléphone est fermé à son tour.
        connecter(telephone, "neuf").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.motif").value("ANCIEN_TELEPHONE"));
    }

    @Test
    void reconnexionSurLeMemeTelephoneNeFermeRien() throws Exception {
        String telephone = chauffeur(null);
        jdbc.sql("INSERT INTO appareil_connu VALUES (:t, 'tel-1', now(), 'test')").param("t", telephone).update();
        connecter(telephone, "tel-1").andExpect(status().isOk());
        java.time.Instant avant = java.time.Instant.now().minusSeconds(5);
        connecter(telephone, "tel-1").andExpect(status().isOk());
        assertThat(situation(telephone, avant)).isEqualTo(200);
    }
}
