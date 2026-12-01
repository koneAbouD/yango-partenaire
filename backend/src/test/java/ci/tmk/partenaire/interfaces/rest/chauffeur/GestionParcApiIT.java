package ci.tmk.partenaire.interfaces.rest.chauffeur;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Chauffeurs et véhicules ajoutés depuis le back-office (ADR 0023). */
@AutoConfigureMockMvc
class GestionParcApiIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    private static JwtRequestPostProcessor role(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "u." + role.toLowerCase()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private ResultActions ajouterChauffeur(JwtRequestPostProcessor qui, UUID id, String telephone, String vehicule)
            throws Exception {
        String corps = """
                {"id": "%s", "prenom": "Moussa", "nom": "Diallo", "telephone": "%s", "numeroPermis": "CI %s",
                 "permisDelivreLe": "2019-03-01", "permisExpireLe": "%s", "saisieLe": "2026-11-28T09:00:00Z"%s}
                """.formatted(id, telephone, telephone.substring(4), LocalDate.now().plusYears(3),
                vehicule == null ? "" : ", \"vehicule\": " + vehicule);
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/chauffeurs").with(qui)
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    @Test
    void chauffeurAjouteParLaGestionEstValideDOfficeSansPhotoNiProspecteur() throws Exception {
        UUID id = UUID.randomUUID();
        String telephone = String.format("05%08d", (int) (Math.random() * 1e8));

        ajouterChauffeur(role("GESTIONNAIRE"), id, telephone, """
                {"marque": "Toyota", "modele": "Yaris", "annee": 2019, "couleur": "GRIS",
                 "immatriculation": "AB-777-CD-01", "boite": "MANUELLE"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("CREATION_EN_COURS"))
                .andExpect(jsonPath("$.prospecteurId").doesNotExist())
                .andExpect(jsonPath("$.vehicule.immatriculation").value("AB777CD01"));

        assertThat(jdbc.sql("SELECT saisi_par FROM inscription_prospect WHERE id = :id").param("id", id)
                .query(String.class).single()).isEqualTo("u.gestionnaire");
        assertThat(jdbc.sql("SELECT count(*) FROM operation_yango WHERE type = 'CREATION_PROFIL' AND ref_interne = :id")
                .param("id", id.toString()).query(Long.class).single()).isEqualTo(1);

        // Renvoi du même dossier (double clic) : rien de plus.
        ajouterChauffeur(role("GESTIONNAIRE"), id, telephone, null).andExpect(status().isCreated());
        assertThat(jdbc.sql("SELECT count(*) FROM operation_yango WHERE type = 'CREATION_PROFIL' AND ref_interne = :id")
                .param("id", id.toString()).query(Long.class).single()).isEqualTo(1);

        // Même téléphone, autre dossier : doublon.
        ajouterChauffeur(role("ADMIN"), UUID.randomUUID(), telephone, null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DOUBLON_INSCRIPTION"));
        ajouterChauffeur(role("PROSPECTEUR"), UUID.randomUUID(), "0544444444", null).andExpect(status().isForbidden());
    }

    @Test
    void vehiculeAjouteChezYangoPuisLieAuChauffeurEtListe() throws Exception {
        String driver = "drv-" + UUID.randomUUID().toString().substring(0, 8);
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", driver, false);
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules())));
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).willReturn(okJson("{\"vehicle_id\": \"car-bo\"}")));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/vehicules").with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"vehicule": {"marque": "Kia", "modele": "Picanto", "annee": 2021, "couleur": "ROUGE",
                                 "immatriculation": "ef 321 gh 01", "boite": "AUTOMATIQUE"}, "chauffeurId": "%s"}
                                """.formatted(chauffeur)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.yangoCarId").value("car-bo"))
                .andExpect(jsonPath("$.immatriculation").value("EF321GH01"));

        YANGO.verify(postRequestedFor(urlPathEqualTo(StubsYango.CREATION_VEHICULE)));
        YANGO.verify(putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .withQueryParam("driver_profile_id", equalTo(driver)).withQueryParam("car_id", equalTo("car-bo")));
        assertThat(jdbc.sql("SELECT yango_car_id FROM vehicule WHERE chauffeur_id = :c").param("c", chauffeur)
                .query(String.class).list()).containsExactly("car-bo");

        // La liste du parc le montre, avec son chauffeur ; recherche tolérante sur la plaque.
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/vehicules").param("q", "EF-321").with(role("SUPERVISEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].marque").value("Kia"))
                .andExpect(jsonPath("$[0].conducteurs[0]").value("Awa Koné"));
        // Liste complète bornée par « limite » (la liste du back-office charge tout le parc).
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/vehicules").param("limite", "1").with(role("GESTIONNAIRE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Déjà dans le parc : refusé, sans nouvelle création.
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/vehicules").with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"vehicule": {"marque": "Kia", "modele": "Picanto", "annee": 2021, "couleur": "ROUGE",
                                 "immatriculation": "EF-321-GH-01", "boite": "AUTOMATIQUE"}}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VEHICULE_EXISTANT"));
        YANGO.verify(1, postRequestedFor(urlPathEqualTo(StubsYango.CREATION_VEHICULE)));
    }
}
