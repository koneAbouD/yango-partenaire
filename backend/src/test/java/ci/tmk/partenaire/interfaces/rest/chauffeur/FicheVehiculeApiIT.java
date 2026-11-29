package ci.tmk.partenaire.interfaces.rest.chauffeur;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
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

/** Fiche et modification d'un véhicule du parc depuis le back-office (ADR 0031). */
@AutoConfigureMockMvc
class FicheVehiculeApiIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    private String voiture;
    private UUID chauffeur;

    @BeforeEach
    void vehiculeLieAUnChauffeur() {
        voiture = "car-" + UUID.randomUUID();
        chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        jdbc.sql("""
                        INSERT INTO vehicule (chauffeur_id, yango_car_id, immatriculation, marque, modele)
                        VALUES (:id, :car, '4001CI01', 'Kia', 'Rio')
                        """).param("id", chauffeur).param("car", voiture).update();
        jdbc.sql("""
                        INSERT INTO vehicule_parc (yango_car_id, immatriculation, immatriculation_normalisee, marque,
                            modele, annee, couleur, statut, vu_le)
                        VALUES (:car, '4001CI01', '4001CI01', 'Kia', 'Rio', 2018, 'Белый', 'working', now())
                        """).param("car", voiture).update();
    }

    private static JwtRequestPostProcessor role(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "u." + role.toLowerCase()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private ResultActions fiche(String role) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/vehicules/{id}", voiture).with(role(role)));
    }

    private ResultActions modifier(String role, String corps) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.patch("/api/v1/vehicules/{id}", voiture).with(role(role))
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private void yangoDecrit(String corps) {
        YANGO.stubFor(get(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).withQueryParam("vehicle_id", equalTo(voiture))
                .willReturn(okJson(corps)));
    }

    private String enBase(String sql) {
        return jdbc.sql(sql).param("car", voiture).query(String.class).single();
    }

    @Test
    void ficheLueChezYangoEtReporteeDansLaCopieLocale() throws Exception {
        yangoDecrit(StubsYango.detailVehicule("4001CI01", "Kia", "Rio", "Серый", "automatic", "repairing"));
        UUID ancien = Donnees.chauffeur(jdbc, "BRONZE");
        jdbc.sql("""
                        INSERT INTO changement_vehicule (chauffeur_id, ancien_yango_car_id, nouveau_yango_car_id, origine, date)
                        VALUES (:ancien, :car, 'car-autre', 'YANGO', now() - interval '2 days'),
                               (:id, NULL, :car, 'GESTION', now() - interval '1 day')
                        """).param("ancien", ancien).param("id", chauffeur).param("car", voiture).update();

        fiche("SUPERVISEUR").andExpect(status().isOk())
                .andExpect(jsonPath("$.immatriculation").value("4001CI01"))
                .andExpect(jsonPath("$.couleur").value("GRIS"))
                .andExpect(jsonPath("$.boite").value("AUTOMATIQUE"))
                .andExpect(jsonPath("$.statut").value("repairing"))
                .andExpect(jsonPath("$.indicatif").value("indicatif-1"))
                .andExpect(jsonPath("$.annee").value(2019))
                .andExpect(jsonPath("$.conducteurs[0]").value("Awa Koné"))
                .andExpect(jsonPath("$.chauffeurs[0].id").value(chauffeur.toString()))
                .andExpect(jsonPath("$.chauffeurs[0].telephone").value(org.hamcrest.Matchers.containsString("•")))
                .andExpect(jsonPath("$.historique.length()").value(2))
                .andExpect(jsonPath("$.historique[0].chauffeurId").value(chauffeur.toString()))
                .andExpect(jsonPath("$.historique[0].evenement").value("PRIS"))
                .andExpect(jsonPath("$.historique[0].origine").value("GESTION"))
                .andExpect(jsonPath("$.historique[1].chauffeurId").value(ancien.toString()))
                .andExpect(jsonPath("$.historique[1].evenement").value("QUITTE"))
                .andExpect(jsonPath("$.aJour").value(true));

        assertThat(enBase("SELECT statut || ' ' || couleur || ' ' || annee FROM vehicule_parc WHERE yango_car_id = :car"))
                .isEqualTo("repairing Серый 2019");
    }

    @Test
    void yangoInjoignableLaCopieLocaleSuffitInconnuDonne404() throws Exception {
        YANGO.stubFor(get(urlPathEqualTo(StubsYango.CREATION_VEHICULE))
                .willReturn(aResponse().withStatus(503)));
        fiche("GESTIONNAIRE").andExpect(status().isOk())
                .andExpect(jsonPath("$.marque").value("Kia"))
                .andExpect(jsonPath("$.couleurYango").value("Белый"))
                .andExpect(jsonPath("$.boite").doesNotExist())
                .andExpect(jsonPath("$.aJour").value(false));

        YANGO.resetAll();
        YANGO.stubFor(get(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).willReturn(aResponse().withStatus(404)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"code\": \"not_found\", \"message\": \"Vehicle not found\"}")));
        fiche("GESTIONNAIRE").andExpect(status().isNotFound());
    }

    @Test
    void modificationNeRemplaceQueLesChampsSaisisPuisMetToutAJour() throws Exception {
        String avant = StubsYango.detailVehicule("4001CI01", "Kia", "Rio", "Белый", "mechanical", "working");
        String apres = StubsYango.detailVehicule("AB-123-CD-01", "Kia", "Rio", "Черный", "mechanical", "not_working");
        YANGO.stubFor(get(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).inScenario("v").whenScenarioStateIs(STARTED)
                .willReturn(okJson(avant)));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).inScenario("v").whenScenarioStateIs(STARTED)
                .willReturn(okJson("{}")).willSetStateTo("modifie"));
        YANGO.stubFor(get(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).inScenario("v").whenScenarioStateIs("modifie")
                .willReturn(okJson(apres)));
        // Plaque libre dans le parc.
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules())));

        // Marque identique et champs vides : inchangés.
        modifier("GESTIONNAIRE", """
                {"marque": "Kia", "modele": "", "immatriculation": "ab 123 cd 01", "couleur": "NOIR",
                 "statut": "not_working"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.immatriculation").value("AB-123-CD-01"))
                .andExpect(jsonPath("$.couleur").value("NOIR"))
                .andExpect(jsonPath("$.statut").value("not_working"));

        YANGO.verify(1, putRequestedFor(urlPathEqualTo(StubsYango.CREATION_VEHICULE))
                .withQueryParam("vehicle_id", equalTo(voiture))
                .withHeader("X-Park-ID", equalTo("parc-test"))
                .withRequestBody(equalToJson("""
                        {"park_profile": {"callsign": "indicatif-1", "status": "not_working", "amenities": ["wifi"],
                                          "is_park_property": true},
                         "vehicle_licenses": {"licence_plate_number": "AB123CD01", "registration_certificate": "RC-1"},
                         "vehicle_specifications": {"brand": "Kia", "model": "Rio", "color": "Черный", "year": 2019,
                                                    "transmission": "mechanical", "vin": "VIN123", "mileage": 42000}}
                        """)));
        assertThat(enBase("SELECT immatriculation_normalisee || ' ' || statut FROM vehicule_parc WHERE yango_car_id = :car"))
                .isEqualTo("AB123CD01 not_working");
        // Le chauffeur lié voit la nouvelle plaque.
        assertThat(enBase("SELECT immatriculation FROM vehicule WHERE yango_car_id = :car")).isEqualTo("AB-123-CD-01");
        assertThat(enBase("""
                SELECT utilisateur || ' ' || avant::text FROM audit_log
                 WHERE action = 'VEHICULE_MODIFIE' AND entite = 'vehicule:' || :car""")).startsWith("u.gestionnaire ")
                .contains("4001CI01").doesNotContain("Kia");
    }

    @Test
    void rienDeChangeRienNEstEnvoye() throws Exception {
        yangoDecrit(StubsYango.detailVehicule("4001CI01", "Kia", "Rio", "Белый", "mechanical", "working"));

        modifier("ADMIN", """
                {"marque": "Kia", "immatriculation": "4001-CI-01", "couleur": "BLANC", "boite": "MANUELLE"}""")
                .andExpect(status().isOk()).andExpect(jsonPath("$.aJour").value(true));

        YANGO.verify(0, putRequestedFor(urlPathEqualTo(StubsYango.CREATION_VEHICULE)));
    }

    @Test
    void refusAvantYangoEtRefusDeYango() throws Exception {
        yangoDecrit(StubsYango.detailVehicule("4001CI01", "Kia", "Rio", "Белый", "mechanical", "working"));
        String autre = "car-" + UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO vehicule_parc (yango_car_id, immatriculation, immatriculation_normalisee, statut, vu_le)
                        VALUES (:car, '4002 CI 01', '4002CI01', 'working', now())
                        """).param("car", autre).update();

        modifier("GESTIONNAIRE", "{\"immatriculation\": \"4002CI01\"}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VEHICULE_EXISTANT"));
        modifier("GESTIONNAIRE", "{\"immatriculation\": \"ABCDEF\"}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PLAQUE_INVALIDE"));
        modifier("GESTIONNAIRE", "{\"annee\": 1950}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VEHICULE_ANNEE_INVALIDE"));
        modifier("GESTIONNAIRE", "{\"statut\": \"pending\"}").andExpect(status().isBadRequest());
        modifier("GESTIONNAIRE", "{\"marque\": \"<b>\"}").andExpect(status().isBadRequest());
        modifier("SUPERVISEUR", "{\"marque\": \"Toyota\"}").andExpect(status().isForbidden());
        YANGO.verify(0, putRequestedFor(urlPathEqualTo(StubsYango.CREATION_VEHICULE)));

        YANGO.stubFor(put(urlPathEqualTo(StubsYango.CREATION_VEHICULE)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"code\": \"invalid_brand\", \"message\": \"Unknown brand\"}")));
        modifier("GESTIONNAIRE", "{\"marque\": \"Toyotta\"}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MODIFICATION_VEHICULE_REFUSEE"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Unknown brand")));
        assertThat(enBase("SELECT marque FROM vehicule WHERE yango_car_id = :car")).isEqualTo("Kia");
        assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'VEHICULE_MODIFIE' AND entite = :e")
                .param("e", "vehicule:" + voiture).query(Integer.class).single()).isZero();
    }
}
