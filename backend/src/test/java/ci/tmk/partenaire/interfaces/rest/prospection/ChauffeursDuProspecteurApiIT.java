package ci.tmk.partenaire.interfaces.rest.prospection;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Le prospecteur consulte ses chauffeurs et gère leur véhicule (ADR 0024). */
@AutoConfigureMockMvc
class ChauffeursDuProspecteurApiIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    private static JwtRequestPostProcessor prospecteur(String telephone) {
        return jwt().jwt(j -> j.claim("telephone", telephone)).authorities(new SimpleGrantedAuthority("ROLE_PROSPECTEUR"));
    }

    private String numero() {
        return String.format("07%08d", (int) (Math.random() * 1e8));
    }

    private UUID prospecteurEnBase(String telephone) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone) VALUES (:id, 'Inza Bamba', :t)")
                .param("id", id).param("t", telephone).update();
        return id;
    }

    private UUID dossier(String telProspecteur) throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospects").with(prospecteur(telProspecteur))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"id": "%s", "prenom": "Awa", "nom": "Koné", "telephone": "%s", "numeroPermis": "CI %s",
                                 "permisDelivreLe": "2020-01-15", "permisExpireLe": "%s",
                                 "saisieLe": "2026-11-28T08:00:00Z"}
                                """.formatted(id, numero(), id.toString().substring(0, 6), LocalDate.now().plusYears(2))))
                .andExpect(status().isCreated());
        return id;
    }

    @Test
    void profilPuisAffectationParPlaqueEtAjoutDeVehicule() throws Exception {
        String tel = "+225" + numero();
        prospecteurEnBase(tel);
        UUID inscription = dossier(tel);

        // Profil pas encore créé chez Yango : visible, mais pas de véhicule à gérer.
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/chauffeurs/{id}", inscription)
                        .with(prospecteur(tel)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profilCree").value(false))
                .andExpect(jsonPath("$.inscription.nom").value("Koné"));
        mvc.perform(MockMvcRequestBuilders.put("/api/v1/prospecteurs/me/chauffeurs/{id}/vehicule", inscription)
                        .with(prospecteur(tel)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"immatriculation\": \"AB-123-CD-01\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFIL_NON_CREE"));

        // Profil créé : le chauffeur est rattaché au dossier.
        String driver = "drv-" + UUID.randomUUID().toString().substring(0, 8);
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", driver, false);
        jdbc.sql("UPDATE inscription_prospect SET statut = 'CREEE', chauffeur_id = :c WHERE id = :i")
                .param("c", chauffeur).param("i", inscription).update();

        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules(
                StubsYango.vehicule("car-parc", "AB-123-CD-01", "Toyota", "Yaris", "no_driver")))));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));
        mvc.perform(MockMvcRequestBuilders.put("/api/v1/prospecteurs/me/chauffeurs/{id}/vehicule", inscription)
                        .with(prospecteur(tel)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"immatriculation\": \"AB123CD01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marque").value("Toyota"));
        YANGO.verify(putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .withQueryParam("driver_profile_id", equalTo(driver)).withQueryParam("car_id", equalTo("car-parc")));

        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/chauffeurs/{id}", inscription)
                        .with(prospecteur(tel)))
                .andExpect(jsonPath("$.profilCree").value(true))
                .andExpect(jsonPath("$.vehicule.immatriculation").value("AB-123-CD-01"));

        // Prospecteur autorisé à créer sans validation (ADR 0025) : nouveau véhicule ajouté au parc directement.
        jdbc.sql("UPDATE prospecteur SET creation_directe = true WHERE telephone = :t").param("t", tel).update();
        YANGO.resetMappings();
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules())));
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).willReturn(okJson("{\"vehicle_id\": \"car-neuf\"}")));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.delete(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .willReturn(okJson("{}")));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/prospecteurs/me/chauffeurs/{id}/vehicules", inscription)
                        .with(prospecteur(tel)).contentType(MediaType.APPLICATION_JSON).content("""
                                {"marque": "Kia", "modele": "Rio", "annee": 2022, "couleur": "NOIR",
                                 "immatriculation": "EF 456 GH 01", "boite": "MANUELLE"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.enAttente").value(false))
                .andExpect(jsonPath("$.immatriculation").value("EF456GH01"));
        assertThat(jdbc.sql("SELECT yango_car_id FROM vehicule WHERE chauffeur_id = :c").param("c", chauffeur)
                .query(String.class).list()).containsExactly("car-neuf");

        // Un autre prospecteur ne voit pas ce chauffeur.
        String autre = "+225" + numero();
        prospecteurEnBase(autre);
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/chauffeurs/{id}", inscription)
                        .with(prospecteur(autre)))
                .andExpect(status().isNotFound());
    }

    private static JwtRequestPostProcessor role(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "u." + role.toLowerCase()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private UUID chauffeurCree(String tel) throws Exception {
        UUID inscription = dossier(tel);
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", "drv-" + UUID.randomUUID().toString().substring(0, 8), false);
        jdbc.sql("UPDATE inscription_prospect SET statut = 'CREEE', chauffeur_id = :c WHERE id = :i")
                .param("c", chauffeur).param("i", inscription).update();
        return inscription;
    }

    @Test
    void prospecteurNonAutoriseDemandeUnNouveauVehiculeQueLaGestionValide() throws Exception {
        String tel = "+225" + numero();
        prospecteurEnBase(tel);
        UUID inscription = chauffeurCree(tel);
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules())));

        String demande = com.jayway.jsonpath.JsonPath.read(mvc.perform(MockMvcRequestBuilders
                        .post("/api/v1/prospecteurs/me/chauffeurs/{id}/vehicules", inscription).with(prospecteur(tel))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"marque": "Suzuki", "modele": "Dzire", "annee": 2021, "couleur": "BLANC",
                                 "immatriculation": "JK-789-LM-01", "boite": "AUTOMATIQUE"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.enAttente").value(true))
                .andReturn().getResponse().getContentAsString(), "$.demandeId");
        YANGO.verify(0, com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor(
                urlPathEqualTo(StubsYango.CREATION_VEHICULE)));
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE gabarit = 'VEHICULE_A_VALIDER'")
                .query(Long.class).single()).isPositive();

        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/chauffeurs/{id}", inscription)
                        .with(prospecteur(tel)))
                .andExpect(jsonPath("$.demandeVehicule.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.demandeVehicule.immatriculation").value("JK789LM01"));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/vehicules/demandes").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].prospecteur").value("Inza Bamba"))
                .andExpect(jsonPath("$[0].chauffeur").value("Awa Koné"));

        // La gestion accepte : créé chez Yango et lié au chauffeur.
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).willReturn(okJson("{\"vehicle_id\": \"car-dem\"}")));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/vehicules/demandes/{id}/acceptation", demande)
                        .with(role("GESTIONNAIRE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yangoCarId").value("car-dem"));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/prospecteurs/me/chauffeurs/{id}", inscription)
                        .with(prospecteur(tel)))
                .andExpect(jsonPath("$.demandeVehicule.statut").value("ACCEPTEE"))
                .andExpect(jsonPath("$.vehicule.immatriculation").value("JK789LM01"));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/vehicules/demandes").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$[?(@.id == '%s')]", demande).doesNotExist());
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/vehicules/demandes").param("statut", "ACCEPTEE")
                        .with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$[?(@.id == '%s')].decideLe", demande).isNotEmpty());
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/vehicules/demandes")
                        .param("statut", "EN_ATTENTE,ACCEPTEE,REFUSEE").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$[?(@.id == '%s')]", demande).exists());
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/vehicules/demandes/{id}/refus", demande)
                        .with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON).content("{\"motif\": \"x\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DEMANDE_CLOSE"));
    }

    @Test
    void creationDirecteValideLeDossierDesLaPhotoDuPermis() throws Exception {
        String tel = "+225" + numero();
        UUID prospecteur = prospecteurEnBase(tel);
        mvc.perform(MockMvcRequestBuilders.patch("/api/v1/prospecteurs/{id}/creation-directe", prospecteur)
                        .with(prospecteur(tel)).contentType(MediaType.APPLICATION_JSON).content("{\"actif\": true}"))
                .andExpect(status().isForbidden());
        mvc.perform(MockMvcRequestBuilders.patch("/api/v1/prospecteurs/{id}/creation-directe", prospecteur)
                        .with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON).content("{\"actif\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creationDirecte").value(true));

        UUID inscription = dossier(tel);
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE gabarit = 'INSCRIPTION_A_VALIDER' AND reference = :r")
                .param("r", inscription.toString()).query(Long.class).single()).isZero();
        for (String type : new String[]{"PERMIS", "PHOTO_CHAUFFEUR"}) {
            mvc.perform(MockMvcRequestBuilders.multipart("/api/v1/prospects/{id}/documents", inscription)
                            .file(new org.springframework.mock.web.MockMultipartFile("fichier", "p.jpg", "image/jpeg",
                                    "jpeg".getBytes()))
                            .param("type", type).param("latitude", "5.3").param("longitude", "-4.0")
                            .param("prisLe", "2026-11-28T08:00:00Z").with(prospecteur(tel)))
                    .andExpect(status().isOk());
        }
        assertThat(jdbc.sql("SELECT statut FROM inscription_prospect WHERE id = :i").param("i", inscription)
                .query(String.class).single()).isEqualTo("CREATION_EN_COURS");
        assertThat(jdbc.sql("SELECT count(*) FROM document_inscription WHERE inscription_id = :i")
                .param("i", inscription).query(Long.class).single()).isEqualTo(2);
    }
}
