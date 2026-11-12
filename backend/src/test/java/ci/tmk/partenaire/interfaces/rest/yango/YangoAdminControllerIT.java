package ci.tmk.partenaire.interfaces.rest.yango;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.services.OperationYangoService;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class YangoAdminControllerIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    @Autowired
    OperationYangoService operations;

    private static JwtRequestPostProcessor role(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "u." + role.toLowerCase())
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void reserveALAdministrateur() throws Exception {
        mvc.perform(get("/api/v1/yango/sync")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/yango/sync").with(role("GESTIONNAIRE"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/yango/sync").with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flux.length()").value(FluxSync.values().length));
    }

    @Test
    void relanceDUneOperationNonEnEchecRenvoieUnProblemeRfc7807() throws Exception {
        UUID id = operations.planifierEcriture(TypeOperationYango.TOPUP, UUID.randomUUID(),
                UUID.randomUUID().toString(), EcritureSoldeYango.recharge("drv-1", 1000, null), "test");

        mvc.perform(post("/api/v1/yango/operations/{id}/relance", id).with(role("ADMIN")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("OPERATION_NON_RELANCABLE"));
        mvc.perform(post("/api/v1/yango/operations/{id}/relance", UUID.randomUUID()).with(role("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void confirmationEtAbandonDeSaisiesManuelles() throws Exception {
        UUID aConfirmer = operationEnSaisieManuelle();
        UUID aAbandonner = operationEnSaisieManuelle();

        mvc.perform(post("/api/v1/yango/operations/{id}/saisie-manuelle", aConfirmer).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reference\": \"\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/yango/operations/{id}/saisie-manuelle", aConfirmer).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reference\": \"CR-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("SUCCES"))
                .andExpect(jsonPath("$.referenceManuelle").value("CR-1"));
        mvc.perform(post("/api/v1/yango/operations/{id}/abandon", aAbandonner).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motif\": \"Doublon\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ECHEC"));
    }

    private UUID operationEnSaisieManuelle() {
        UUID id = operations.planifierEcriture(TypeOperationYango.TOPUP, UUID.randomUUID(),
                UUID.randomUUID().toString(), EcritureSoldeYango.recharge("drv-1", 1000, null), "test");
        jdbc.sql("UPDATE operation_yango SET statut = 'SAISIE_MANUELLE' WHERE id = :id").param("id", id).update();
        return id;
    }

    @Test
    void parametrageDeLUsageDUneCategorie() throws Exception {
        jdbc.sql("INSERT INTO categorie_transaction_yango (id, nom, groupe) VALUES ('partner_ride_fee', 'Commission', 'Frais')")
                .update();

        mvc.perform(put("/api/v1/yango/categories/partner_ride_fee/usage").with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"usage\": \"COMMISSION_PARC\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/yango/categories").with(role("ADMIN")))
                .andExpect(jsonPath("$[0].usage").value("COMMISSION_PARC"));
        mvc.perform(put("/api/v1/yango/categories/inconnue/usage").with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"usage\": \"BONUS\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void synchronisationDesReglesDeTravailForcee() throws Exception {
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(
                        com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo("/v1/parks/driver-work-rules"))
                .willReturn(com.github.tomakehurst.wiremock.client.WireMock.okJson(
                        "{\"rules\": [{\"id\": \"r1\", \"name\": \"Standard\", \"is_enabled\": true}]}")));

        mvc.perform(post("/api/v1/yango/sync/REGLES_TRAVAIL").with(role("ADMIN"))).andExpect(status().isAccepted());

        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(get("/api/v1/yango/regles-travail").with(role("ADMIN")))
                        .andExpect(jsonPath("$[0].nom").value("Standard")));
    }
}
