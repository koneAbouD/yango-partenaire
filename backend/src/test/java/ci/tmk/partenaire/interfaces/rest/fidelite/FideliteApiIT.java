package ci.tmk.partenaire.interfaces.rest.fidelite;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import ci.tmk.partenaire.application.usecases.fidelite.GererParrainageUseCase;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.TestIntegration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class FideliteApiIT extends TestIntegration {

    private static final String PROMOTION = """
            {"code": "WEEKEND", "libelle": "Bonus du week-end",
             "definition": {"type": "BONUS_OBJECTIF", "cible": {"tous": true},
                            "periode": {"debut": "2026-11-01", "recurrence": "HEBDOMADAIRE"},
                            "conditions": [{"metrique": "COURSES_TERMINEES", "operateur": ">=", "valeur": 40}],
                            "recompense": {"type": "MONTANT", "valeur": 2000}, "budgetMax": 50000}}
            """;

    @Autowired
    MockMvc mvc;

    private static JwtRequestPostProcessor role(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "u." + role.toLowerCase()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static JwtRequestPostProcessor chauffeur(String telephone) {
        return jwt().jwt(j -> j.claim("telephone", telephone)).authorities(new SimpleGrantedAuthority("ROLE_CHAUFFEUR"));
    }

    @Test
    void promotionsReserveesALAdministrateurEtValideesParSchema() throws Exception {
        mvc.perform(post("/api/v1/promotions").with(role("GESTIONNAIRE")).contentType(MediaType.APPLICATION_JSON)
                        .content(PROMOTION))
                .andExpect(status().isForbidden());
        String reponse = mvc.perform(post("/api/v1/promotions").with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(PROMOTION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.budgetConsomme").value(0))
                .andExpect(jsonPath("$.definition.recompense.valeur").value(2000))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(reponse, "$.id");

        mvc.perform(post("/api/v1/promotions").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content(PROMOTION.replace("WEEKEND", "AUTRE").replace("\"MONTANT\"", "\"CADEAU\"")))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value("REGLE_INVALIDE"));
        mvc.perform(patch("/api/v1/promotions/{id}/activation", id).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"actif\": false}"))
                .andExpect(jsonPath("$.actif").value(false));
        mvc.perform(get("/api/v1/promotions").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/v1/recompenses").param("statut", "EN_ATTENTE").with(role("GESTIONNAIRE")))
                .andExpect(status().isOk());
    }

    @Test
    void espaceFideliteDuChauffeurEtParrainage() throws Exception {
        UUID parrain = Donnees.chauffeur(jdbc, "OR");
        UUID filleul = Donnees.chauffeur(jdbc, "BRONZE");
        String telephone = Donnees.telephone(jdbc, filleul);

        mvc.perform(patch("/api/v1/chauffeurs/{id}/parrain", filleul).with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"" + GererParrainageUseCase.code(parrain) + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/chauffeurs/moi/fidelite").with(chauffeur(telephone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.niveau").value("BRONZE"))
                .andExpect(jsonPath("$.niveauSuivant").value("ARGENT"))
                .andExpect(jsonPath("$.pointsParEchange").value(500));
        mvc.perform(post("/api/v1/chauffeurs/moi/points/echange").with(chauffeur(telephone))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"lots\": 1}"))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value("POINTS_INSUFFISANTS"));
        mvc.perform(get("/api/v1/chauffeurs/{id}/fidelite", parrain).with(chauffeur(telephone)))
                .andExpect(status().isForbidden());
    }

    @Test
    void grilleDesNiveauxSeuilsCroissants() throws Exception {
        mvc.perform(get("/api/v1/niveaux").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[1].code").value("ARGENT"));
        mvc.perform(put("/api/v1/niveaux/ARGENT").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"libelle": "Argent", "seuilCourses": 200, "plafondCredit": 20000, "delaiHeures": 72,
                                 "nombreVersements": 1, "validationAuto": true, "multiplicateurPoints": 1.2}
                                """))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value("SEUILS_NON_CROISSANTS"));
        mvc.perform(put("/api/v1/niveaux/ARGENT").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"libelle": "Argent", "seuilCourses": 80, "plafondCredit": 20000, "delaiHeures": 72,
                                 "nombreVersements": 1, "validationAuto": true, "multiplicateurPoints": 1.2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delaiHeures").value(72));
    }
}
