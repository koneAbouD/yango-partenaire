package ci.tmk.partenaire.interfaces.rest.chauffeur;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.usecases.prospection.GetInscriptionsUseCase;
import ci.tmk.partenaire.application.usecases.yango.TraiterOutboxYangoUseCase;
import ci.tmk.partenaire.support.Donnees;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Modification d'un chauffeur (ADR 0026) : prospecteur pendant le délai, gestion sans délai, Yango d'abord. */
@AutoConfigureMockMvc
class ModificationChauffeurApiIT extends TestIntegration {

    private static final String PROFIL = "/v2/parks/contractors/driver-profile";
    private static final String PROFIL_YANGO = """
            {"account": {"balance_limit": "0", "work_rule_id": "regle-bienvenue"},
             "order_provider": {"platform": true, "partner": true},
             "person": {"full_name": {"first_name": "Awa", "last_name": "Koné"},
                        "contact_info": {"phone": "+2250701020304"},
                        "driver_license": {"country": "civ", "number": "CI1", "issue_date": "2020-01-15",
                                           "expiry_date": "2030-01-15"}},
             "profile": {"hire_date": "2026-11-28", "work_status": "working"}}
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    TraiterOutboxYangoUseCase outbox;

    @Autowired
    GetInscriptionsUseCase lecture;

    private static JwtRequestPostProcessor gestion() {
        return jwt().jwt(j -> j.claim("preferred_username", "u.gestionnaire"))
                .authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"));
    }

    private static JwtRequestPostProcessor prospecteur(String telephone) {
        return jwt().jwt(j -> j.claim("telephone", telephone)).authorities(new SimpleGrantedAuthority("ROLE_PROSPECTEUR"));
    }

    private static String numero(String prefixe) {
        return prefixe + String.format("%08d", (int) (Math.random() * 1e8));
    }

    private String creerProspecteur() throws Exception {
        String reponse = mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Kouadio\", \"telephone\": \"" + numero("07") + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(reponse, "$.telephone");
    }

    private UUID inscrire(String prospecteur, String telephone, String permis) throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospects").with(prospecteur(prospecteur))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"id": "%s", "prenom": "Awa", "nom": "Kone", "telephone": "%s", "numeroPermis": "%s",
                                 "permisDelivreLe": "2020-01-15", "permisExpireLe": "%s", "saisieLe": "2026-11-12T08:00:00Z"}
                                """.formatted(id, telephone, permis, LocalDate.now().plusYears(2))))
                .andExpect(status().isCreated());
        return id;
    }

    /** Dossier validé et profil créé chez Yango ; renvoie l'identifiant de la fiche chauffeur. */
    private UUID creerChezYango(String prospecteur, UUID id, String yangoId) throws Exception {
        mvc.perform(multipart("/api/v1/prospects/{id}/documents", id)
                        .file(new MockMultipartFile("fichier", "permis.jpg", "image/jpeg", "jpeg".getBytes()))
                        .param("type", "PERMIS").param("latitude", "5.348").param("longitude", "-4.028")
                        .param("prisLe", "2026-11-12T08:01:00Z").with(prospecteur(prospecteur)))
                .andExpect(status().isOk());
        YANGO.stubFor(post(urlPathEqualTo(PROFIL)).willReturn(okJson("{\"contractor_profile_id\": \"" + yangoId + "\"}")));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospects/{id}/validation", id).with(gestion())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\": \"VALIDER\"}"))
                .andExpect(status().isOk());
        outbox.envoyerOperationsEnAttente();
        await().atMost(Duration.ofSeconds(10)).until(() -> lecture.parId(id).statut() == StatutInscription.CREEE);
        return lecture.parId(id).chauffeurId();
    }

    private ResultActions modifierParProspecteur(String prospecteur, UUID id, String corps) throws Exception {
        return mvc.perform(patch("/api/v1/prospecteurs/me/chauffeurs/{id}", id).with(prospecteur(prospecteur))
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private void vieillirProfil(UUID id, int minutes) {
        jdbc.sql("UPDATE inscription_prospect SET profil_cree_le = now() - make_interval(mins => :m) WHERE id = :id")
                .param("m", minutes).param("id", id).update();
    }

    private void profilYango() {
        YANGO.stubFor(get(urlPathEqualTo(PROFIL)).willReturn(okJson(PROFIL_YANGO)));
        YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(okJson("{}")));
    }

    @Test
    void avantLaCreationChezYangoLeProspecteurCorrigeSansLimite() throws Exception {
        String moi = creerProspecteur();
        UUID id = inscrire(moi, numero("05"), "CI-" + UUID.randomUUID().toString().substring(0, 8));

        String nouveau = numero("01");
        modifierParProspecteur(moi, id, "{\"nom\": \"Koné\", \"telephone\": \"" + nouveau + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inscription.nom").value("Koné"))
                .andExpect(jsonPath("$.inscription.telephoneMasque").value("••••••••••" + nouveau.substring(6)))
                .andExpect(jsonPath("$.modifiable").value(true))
                .andExpect(jsonPath("$.modifiableJusqua").doesNotExist())
                .andExpect(jsonPath("$.delaiModificationMinutes").value(15));
        // Profil pas encore créé : rien n'est envoyé à Yango ; l'identité chiffrée suit (la création la reprendra).
        assertThat(YANGO.findAll(putRequestedFor(urlPathEqualTo(PROFIL)))).isEmpty();
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospects/{id}/identite", id).with(gestion()))
                .andExpect(jsonPath("$.telephone").value("+225" + nouveau));

        // Un autre prospecteur ne voit pas ce dossier.
        modifierParProspecteur(creerProspecteur(), id, "{\"nom\": \"Yao\"}").andExpect(status().isNotFound());

        // Le délai ne court qu'à partir de la création chez Yango : un dossier ancien reste corrigeable.
        jdbc.sql("UPDATE inscription_prospect SET soumise_le = now() - interval '2 hours' WHERE id = :id")
                .param("id", id).update();
        modifierParProspecteur(moi, id, "{\"prenom\": \"Aya\"}").andExpect(status().isOk());

        mvc.perform(patch("/api/v1/prospects/{id}", id).with(gestion()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Yao\", \"dateNaissance\": \"1991-03-04\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Yao"))
                .andExpect(jsonPath("$.dateNaissance").value("1991-03-04"));
        int traces = jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'CHAUFFEUR_MODIFIE' AND entite = :e")
                .param("e", "inscription:" + id).query(Integer.class).single();
        assertThat(traces).isEqualTo(3);
    }

    @Test
    void profilCreeLaModificationPasseParYangoDAbord() throws Exception {
        String moi = creerProspecteur();
        UUID id = inscrire(moi, numero("05"), "CI-" + UUID.randomUUID().toString().substring(0, 8));
        String yangoId = "drv-" + UUID.randomUUID().toString().substring(0, 8);
        UUID chauffeur = creerChezYango(moi, id, yangoId);
        profilYango();

        String nouveau = numero("01");
        modifierParProspecteur(moi, id, "{\"telephone\": \"" + nouveau + "\", \"permisExpireLe\": \"2031-03-01\"}")
                .andExpect(status().isOk());
        YANGO.verify(putRequestedFor(urlPathEqualTo(PROFIL))
                .withQueryParam("contractor_profile_id", equalTo(yangoId))
                .withRequestBody(matchingJsonPath("$.person.contact_info.phone", equalTo("+225" + nouveau)))
                .withRequestBody(matchingJsonPath("$.person.driver_license.expiry_date", equalTo("2031-03-01")))
                // Le reste du profil est renvoyé tel que Yango l'a donné.
                .withRequestBody(matchingJsonPath("$.account.work_rule_id", equalTo("regle-bienvenue"))));
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo("+225" + nouveau);
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/chauffeurs/{id}", id).with(prospecteur(moi)))
                .andExpect(jsonPath("$.modifiable").value(true))
                .andExpect(jsonPath("$.modifiableJusqua").isNotEmpty());

        // 15 minutes après la création chez Yango, le prospecteur ne peut plus ; la gestion, si.
        vieillirProfil(id, 16);
        modifierParProspecteur(moi, id, "{\"nom\": \"Yao\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DELAI_MODIFICATION_DEPASSE"));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/chauffeurs/{id}", id).with(prospecteur(moi)))
                .andExpect(jsonPath("$.modifiable").value(false))
                .andExpect(jsonPath("$.modifiableJusqua").doesNotExist());
        mvc.perform(patch("/api/v1/chauffeurs/{id}", chauffeur).with(gestion()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Yao\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Yao"));

        // Le numéro, identifiant de connexion, ne se change plus ici (ADR 0037).
        mvc.perform(patch("/api/v1/chauffeurs/{id}", chauffeur).with(gestion()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\": \"" + numero("07") + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TELEPHONE_PAR_DEMANDE"));
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo("+225" + nouveau);

        // Yango refuse : rien ne change ici.
        YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"code\": \"invalid_name\", \"message\": \"name is invalid\"}")));
        mvc.perform(patch("/api/v1/chauffeurs/{id}", chauffeur).with(gestion()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Bamba\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MODIFICATION_REFUSEE"));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}", chauffeur).with(gestion()))
                .andExpect(jsonPath("$.nom").value("Yao"));
    }

    @Test
    void laGestionModifieUnChauffeurImporteDeYango() throws Exception {
        String yangoId = "drv-" + UUID.randomUUID().toString().substring(0, 8);
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", yangoId, false);
        UUID autre = Donnees.chauffeur(jdbc, "BRONZE");
        profilYango();

        mvc.perform(patch("/api/v1/chauffeurs/{id}", chauffeur).with(gestion()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prenom\": \"Aminata\", \"numeroPermis\": \"ci 99-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prenom").value("Aminata"));
        YANGO.verify(putRequestedFor(urlPathEqualTo(PROFIL))
                .withRequestBody(matchingJsonPath("$.person.full_name.first_name", equalTo("Aminata")))
                .withRequestBody(matchingJsonPath("$.person.driver_license.number", equalTo("CI991"))));

        // Le permis d'un autre chauffeur du parc est refusé avant tout appel à Yango.
        YANGO.resetRequests();
        jdbc.sql("UPDATE chauffeur SET permis_normalise = 'CI777' WHERE id = :id").param("id", autre).update();
        mvc.perform(patch("/api/v1/chauffeurs/{id}", chauffeur).with(gestion()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroPermis\": \"CI 777\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DOUBLON_PARC"));
        assertThat(YANGO.findAll(putRequestedFor(urlPathEqualTo(PROFIL)))).isEmpty();

        // Réservé à la gestion.
        mvc.perform(patch("/api/v1/chauffeurs/{id}", chauffeur).with(prospecteur("+2250700000000"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"prenom\": \"X\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void laGestionLitLIdentiteChezYangoPourPreremplirEtLaLectureEstTracee() throws Exception {
        String yangoId = "drv-" + UUID.randomUUID().toString().substring(0, 8);
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", yangoId, false);
        YANGO.stubFor(get(urlPathEqualTo(PROFIL)).withQueryParam("contractor_profile_id", equalTo(yangoId))
                .willReturn(okJson("""
                        {"person": {"full_name": {"first_name": "Awa", "last_name": "Koné"},
                                    "contact_info": {"phone": "+2250701020304"},
                                    "driver_license": {"country": "civ", "number": "CI123456",
                                                       "issue_date": "2020-01-15T00:00:00+0000",
                                                       "expiry_date": "2030-01-15", "birth_date": "1990-05-02"},
                                    "driver_license_experience": {"total_since_date": "2015-06-01"}}}
                        """)));

        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}/identite", chauffeur).with(gestion()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroPermis").value("CI123456"))
                .andExpect(jsonPath("$.permisPays").value("civ"))
                .andExpect(jsonPath("$.permisDelivreLe").value("2020-01-15"))
                .andExpect(jsonPath("$.permisExpireLe").value("2030-01-15"))
                .andExpect(jsonPath("$.dateNaissance").value("1990-05-02"))
                .andExpect(jsonPath("$.conduitDepuis").value("2015-06-01"))
                .andExpect(jsonPath("$.telephone").value("+2250701020304"));
        assertThat(jdbc.sql("""
                        SELECT utilisateur || ' ' || apres::text FROM audit_log
                         WHERE action = 'IDENTITE_LUE' AND entite = :e""")
                .param("e", "chauffeur:" + chauffeur).query(String.class).single())
                .startsWith("u.gestionnaire ").doesNotContain("CI123456");

        // Sans profil Yango, ou Yango en panne : refus explicites ; réservé à la gestion.
        UUID sansProfil = jdbc.sql("""
                        INSERT INTO chauffeur (nom, prenom, telephone, niveau) VALUES ('X', 'Y', :t, 'BRONZE') RETURNING id
                        """).param("t", numero("+22501")).query(UUID.class).single();
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}/identite", sansProfil).with(gestion()))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("PROFIL_YANGO_ABSENT"));
        YANGO.stubFor(get(urlPathEqualTo(PROFIL)).willReturn(aResponse().withStatus(503)));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}/identite", chauffeur).with(gestion()))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("YANGO_INDISPONIBLE"));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}/identite", chauffeur)
                        .with(prospecteur("+2250700000000")))
                .andExpect(status().isForbidden());
    }
}
