package ci.tmk.partenaire.interfaces.rest.auth;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;

import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class AuthApiIT extends TestIntegration {

    private static final String JETONS = "/realms/vtc-manager/protocol/openid-connect/token";

    @Autowired
    MockMvc mvc;

    @Test
    void connexionSansJetonEtRefusEn401() throws Exception {
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo(JETONS))
                .withRequestBody(containing("username=gestionnaire.a"))
                .willReturn(okJson("{\"access_token\": \"a.b.c\", \"refresh_token\": \"r.s.t\", \"expires_in\": 300, "
                        + "\"refresh_expires_in\": 0}")));
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo(JETONS))
                .withRequestBody(containing("username=inconnu"))
                .willReturn(aResponse().withStatus(401).withHeader("Content-Type", "application/json")
                        .withBody("{\"error\": \"invalid_grant\"}")));

        mvc.perform(post("/api/v1/auth/connexion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifiant\": \"gestionnaire.a\", \"motDePasse\": \"MotDePasse-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jetonAcces").value("a.b.c"))
                .andExpect(jsonPath("$.rafraichissementExpireDans").value(0));
        mvc.perform(post("/api/v1/auth/connexion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifiant\": \"inconnu\", \"motDePasse\": \"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"));
        mvc.perform(post("/api/v1/auth/otp/demande").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\": \"0799999999\", \"appareilId\": \"appareil-api\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/otp/verification").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\": \"0799999999\", \"code\": \"123456\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void connexionParTelephoneSansJetonEtNumeroInconnuEn401() throws Exception {
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo(StubsYango.PROFILS))
                .willReturn(okJson(StubsYango.pageProfils(0))));

        mvc.perform(post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\": \"0799999998\", \"appareilId\": \"appareil-api\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("COMPTE_INCONNU"));
        mvc.perform(post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void connexionParTelephonePlafonneeEn429() throws Exception {
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo(StubsYango.PROFILS))
                .willReturn(okJson(StubsYango.pageProfils(0))));

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"telephone\": \"0799999997\", \"appareilId\": \"appareil-api\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\": \"0799999997\", \"appareilId\": \"appareil-api\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TROP_DE_TENTATIVES"));
    }

    @Test
    void choixDuMotDePasseReserveALaGestion() throws Exception {
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo(JETONS))
                .withRequestBody(containing("grant_type=client_credentials"))
                .willReturn(okJson("{\"access_token\": \"jeton-admin\", \"expires_in\": 300}")));
        YANGO.stubFor(put(urlPathEqualTo("/admin/realms/vtc-manager/users/kc-1/reset-password"))
                .willReturn(aResponse().withStatus(204)));

        mvc.perform(post("/api/v1/auth/mot-de-passe").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motDePasse\": \"Un-Mot-De-Passe-Solide\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/mot-de-passe").with(jwt().jwt(j -> j.subject("kc-1"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CHAUFFEUR")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motDePasse\": \"Un-Mot-De-Passe-Solide\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/mot-de-passe").with(jwt().jwt(j -> j.subject("kc-1"))
                                .authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motDePasse\": \"Un-Mot-De-Passe-Solide\"}"))
                .andExpect(status().isNoContent());
    }
}
