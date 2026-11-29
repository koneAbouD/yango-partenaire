package ci.tmk.partenaire.interfaces.rest.prospection;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import ci.tmk.partenaire.support.TestIntegration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class ProspectionApiIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    private static JwtRequestPostProcessor role(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "u." + role.toLowerCase()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static JwtRequestPostProcessor prospecteur(String telephone) {
        return jwt().jwt(j -> j.claim("telephone", telephone)).authorities(new SimpleGrantedAuthority("ROLE_PROSPECTEUR"));
    }

    private String creerProspecteur(String telephone) throws Exception {
        String reponse = mvc.perform(post("/api/v1/prospecteurs").with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Kouadio\", \"telephone\": \"" + telephone + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.telephone").value("+225" + telephone))
                .andExpect(jsonPath("$.creationDirecte").value(false))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(reponse, "$.telephone");
    }

    @Test
    void parcoursDuProspecteurEtFileDuGestionnaire() throws Exception {
        String tel = creerProspecteur("0711111111");
        UUID id = UUID.randomUUID();
        String dossier = """
                {"id": "%s", "prenom": "Awa", "nom": "Koné", "telephone": "0701020304", "numeroPermis": "CI 1",
                 "numeroPiece": "CNI 1", "permisDelivreLe": "2020-01-15", "permisExpireLe": "%s",
                 "latitude": 5.348, "longitude": -4.028, "appareilId": "tel-1", "saisieLe": "2026-11-12T08:00:00Z"}
                """.formatted(id, LocalDate.now().plusYears(2));

        mvc.perform(post("/api/v1/prospects").with(prospecteur(tel)).contentType(MediaType.APPLICATION_JSON).content(dossier))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("SOUMISE"))
                .andExpect(jsonPath("$.telephoneMasque").value("••••••••••0304"));
        mvc.perform(multipart("/api/v1/prospects/{id}/documents", id)
                        .file(new MockMultipartFile("fichier", "permis.jpg", "image/jpeg", "jpeg".getBytes()))
                        .param("type", "PERMIS").param("latitude", "5.348").param("longitude", "-4.028")
                        .param("prisLe", "2026-11-12T08:01:00Z")
                        .with(prospecteur(tel)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("PERMIS"));
        mvc.perform(get("/api/v1/prospects/mes-inscriptions").with(prospecteur(tel)))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/v1/prospecteurs/me/gains").with(prospecteur(tel)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inscrits").value(1))
                .andExpect(jsonPath("$.pipeline[0].seuilActivation").value(10));

        mvc.perform(get("/api/v1/prospects").param("statut", "SOUMISE").with(prospecteur(tel)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/prospects").param("statut", "SOUMISE").with(role("SUPERVISEUR")))
                .andExpect(jsonPath("$[0].id").value(id.toString()));
        mvc.perform(get("/api/v1/prospects/{id}/identite", id).with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$.telephone").value("+2250701020304"))
                .andExpect(jsonPath("$.numeroPermis").value("CI1"));
        String documentId = JsonPath.read(mvc.perform(get("/api/v1/prospects/{id}", id).with(role("GESTIONNAIRE")))
                .andReturn().getResponse().getContentAsString(), "$.documents[0].id");
        mvc.perform(get("/api/v1/prospects/{id}/documents/{doc}", id, documentId).with(role("GESTIONNAIRE")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes("jpeg".getBytes()));
        mvc.perform(post("/api/v1/prospects/{id}/validation", id).with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\": \"VALIDER\"}"))
                // La photo du permis suffit (ADR 0019) : le dossier part à la création du profil Yango.
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CREATION_EN_COURS"));
        // Le filtre « Créés chez Yango » couvre la création en cours et le profil créé.
        mvc.perform(get("/api/v1/prospects").param("statut", "CREATION_EN_COURS,CREEE").with(role("GESTIONNAIRE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]", id.toString()).exists());
        mvc.perform(get("/api/v1/prospects").param("statut", "SOUMISE").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$[?(@.id == '%s')]", id.toString()).doesNotExist());
        mvc.perform(post("/api/v1/prospects/{id}/fraude", id).with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motif\": \"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void administrationDesCommissions() throws Exception {
        mvc.perform(post("/api/v1/commissions/calcul").param("mois", "2026-10").with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/commissions/releves").param("mois", "2026-10").with(role("GESTIONNAIRE")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/prospecteurs/me/gains").with(prospecteur("+2250000000000")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFIL_PROSPECTEUR_INTROUVABLE"));
        mvc.perform(post("/api/v1/prospecteurs").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"X\", \"telephone\": \"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SAISIE_INVALIDE"))
                .andExpect(jsonPath("$.detail").value("Saisie invalide — telephone : numéro de téléphone attendu"));
        // Création sans validation accordée dès la création de la fiche (ADR 0025) ; par défaut, non.
        mvc.perform(post("/api/v1/prospecteurs").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Bamba\", \"telephone\": \"0722222222\", \"type\": \"SALARIE\", "
                                + "\"creationDirecte\": true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creationDirecte").value(true))
                .andExpect(jsonPath("$.type").value("SALARIE"));
        mvc.perform(post("/api/v1/prospecteurs").with(role("SUPERVISEUR")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Yao\", \"telephone\": \"0733333333\"}"))
                .andExpect(status().isForbidden());
        // Un numéro au bon format mais qui n'est pas ivoirien reste refusé par la règle métier.
        mvc.perform(post("/api/v1/prospecteurs").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"X\", \"telephone\": \"12345678\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TELEPHONE_INVALIDE"));
    }
}
