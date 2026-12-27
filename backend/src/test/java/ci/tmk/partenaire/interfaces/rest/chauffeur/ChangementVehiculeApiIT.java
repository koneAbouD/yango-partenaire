package ci.tmk.partenaire.interfaces.rest.chauffeur;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.delete;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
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

import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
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
 * Changement de véhicule par la plaque (ADR 0016) : détacher l'ancien, lier le nouveau. Par le chauffeur, ou par
 * la gestion depuis le back-office (ADR 0030).
 */
@AutoConfigureMockMvc
class ChangementVehiculeApiIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    private UUID chauffeur;
    private String yangoDriverId;
    private String telephone;
    private String ancien;

    @BeforeEach
    void chauffeurAvecVehicule() {
        yangoDriverId = "drv-" + UUID.randomUUID().toString().substring(0, 8);
        chauffeur = Donnees.chauffeur(jdbc, "BRONZE", yangoDriverId, false);
        telephone = Donnees.telephone(jdbc, chauffeur);
        ancien = "car-" + UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO vehicule (chauffeur_id, yango_car_id, immatriculation, marque, modele)
                        VALUES (:id, :car, '1000AB01', 'Kia', 'Rio')
                        """).param("id", chauffeur).param("car", ancien).update();
        YANGO.stubFor(delete(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).willReturn(okJson("{}")));
    }

    private void parcRenvoie(String... vehicules) {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules(vehicules))));
    }

    private JwtRequestPostProcessor jetonChauffeur() {
        return jwt().jwt(j -> j.claim("preferred_username", telephone).claim("telephone", telephone))
                .authorities(new SimpleGrantedAuthority("ROLE_CHAUFFEUR"));
    }

    private ResultActions changer(String plaque) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.put("/api/v1/chauffeurs/moi/vehicule").with(jetonChauffeur())
                .contentType(MediaType.APPLICATION_JSON).content("{\"immatriculation\": \"" + plaque + "\"}"));
    }

    private List<String> vehiculesEnBase() {
        return jdbc.sql("SELECT yango_car_id FROM vehicule WHERE chauffeur_id = :id").param("id", chauffeur)
                .query(String.class).list();
    }

    /** Gabarits des notifications adressées à ce chauffeur (canal PUSH). */
    private List<String> pushPour(UUID destinataire) {
        return jdbc.sql("""
                        SELECT gabarit || ' ' || contenu FROM notification
                         WHERE destinataire_type = 'CHAUFFEUR' AND destinataire_id = :id AND canal = 'PUSH'
                         ORDER BY cree_le
                        """).param("id", destinataire.toString()).query(String.class).list();
    }

    private List<String> alertesGestionPour(UUID preneur) {
        return jdbc.sql("""
                        SELECT gabarit FROM notification WHERE destinataire_type = 'ROLE' AND reference = :ref
                        """).param("ref", "chauffeur:" + preneur).query(String.class).list();
    }

    /** Appels car-bindings dans l'ordre où Yango les a reçus. */
    private List<LoggedRequest> liaisons() {
        // WireMock liste les requêtes de la plus récente à la plus ancienne ; l'heure d'enregistrement, à la
        // milliseconde, ne suffit pas à les départager.
        return YANGO.getAllServeEvents().stream().map(e -> e.getRequest())
                .filter(r -> r.getUrl().startsWith(StubsYango.LIAISON_VEHICULE))
                .toList().reversed();
    }

    @Test
    void detacheLAncienPuisLieLeNouveauEtTrace() throws Exception {
        String nouveau = "car-" + UUID.randomUUID();
        // La recherche texte de Yango est large : seule la plaque exacte compte.
        parcRenvoie(StubsYango.vehicule("car-voisin", "2001CI02", "Kia", "Picanto", "no_driver"),
                StubsYango.vehicule(nouveau, "2001CI01", "Toyota", "Yaris", "no_driver"));

        changer("2001 ci-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.immatriculation").value("2001CI01"))
                .andExpect(jsonPath("$.marque").value("Toyota"))
                .andExpect(jsonPath("$.modele").value("Yaris"));

        assertThat(liaisons()).extracting(r -> r.getMethod() + " " + r.queryParameter("car_id").firstValue())
                .containsExactly("DELETE " + ancien, "PUT " + nouveau);
        assertThat(liaisons()).allSatisfy(r -> assertThat(r.queryParameter("driver_profile_id").firstValue())
                .isEqualTo(yangoDriverId));
        assertThat(vehiculesEnBase()).containsExactly(nouveau);
        assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'CHANGEMENT_VEHICULE' AND entite = :e")
                .param("e", "chauffeur:" + chauffeur).query(Integer.class).single()).isEqualTo(1);

        // Le changement entre dans l'historique du chauffeur.
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/moi/historique").with(jetonChauffeur()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changementsVehicule.length()").value(1))
                .andExpect(jsonPath("$.changementsVehicule[0].ancienneImmatriculation").value("1000AB01"))
                .andExpect(jsonPath("$.changementsVehicule[0].ancienLibelle").value("Kia Rio"))
                .andExpect(jsonPath("$.changementsVehicule[0].nouvelleImmatriculation").value("2001CI01"))
                .andExpect(jsonPath("$.changementsVehicule[0].nouveauLibelle").value("Toyota Yaris"))
                .andExpect(jsonPath("$.changementsVehicule[0].origine").value("APPLICATION"));

        // Le chauffeur est prévenu (ADR 0018) ; véhicule libre et non partagé : la gestion n'est pas alertée.
        assertThat(pushPour(chauffeur)).singleElement().asString()
                .startsWith("VEHICULE_CHANGE ").contains("2001CI01", "Si ce n'est pas vous");
        assertThat(alertesGestionPour(chauffeur)).isEmpty();
    }

    @Test
    void refusSansAppelDeLiaison() throws Exception {
        parcRenvoie(StubsYango.vehicule(ancien, "1000AB01", "Kia", "Rio", "working"));

        changer("9999ZZ01").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VEHICULE_INCONNU"));
        changer("1000 ab 01").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DEJA_VOTRE_VEHICULE"));
        changer(" ").andExpect(status().isBadRequest());
        // Saisie fantaisiste : refusée avant tout appel à Yango (ADR 0020).
        changer("ABCDEF").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PLAQUE_INVALIDE"));
        changer("<b>12</b>").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SAISIE_INVALIDE"));

        YANGO.verify(0, deleteRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)));
        YANGO.verify(0, putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)));
        assertThat(vehiculesEnBase()).containsExactly(ancien);
        assertThat(jdbc.sql("SELECT count(*) FROM changement_vehicule WHERE chauffeur_id = :id").param("id", chauffeur)
                .query(Integer.class).single()).isZero();
    }

    @Test
    void toutVehiculeDuParcSePrendMemeEnServiceOuPartage() throws Exception {
        // Véhicule en service chez Yango et déjà lié à un autre chauffeur : il est partagé, pas refusé.
        String partage = "car-" + UUID.randomUUID();
        UUID autre = Donnees.chauffeur(jdbc, "BRONZE");
        jdbc.sql("""
                        INSERT INTO vehicule (chauffeur_id, yango_car_id, immatriculation, marque, modele)
                        VALUES (:id, :car, '2002CI01', 'Hyundai', 'i10')
                        """).param("id", autre).param("car", partage).update();
        parcRenvoie(StubsYango.vehicule(partage, "2002CI01", "Hyundai", "i10", "working"));

        changer("2002CI01").andExpect(status().isOk()).andExpect(jsonPath("$.immatriculation").value("2002CI01"));

        YANGO.verify(putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).withQueryParam("car_id", equalTo(partage)));
        assertThat(vehiculesEnBase()).containsExactly(partage);
        assertThat(jdbc.sql("SELECT yango_car_id FROM vehicule WHERE chauffeur_id = :id").param("id", autre)
                .query(String.class).list()).containsExactly(partage);
        // Celui qui partageait le véhicule est prévenu ; la gestion n'a pas à l'être, il peut réagir lui-même.
        assertThat(pushPour(autre)).singleElement().asString().startsWith("VEHICULE_PRIS ").contains("2002CI01");
        assertThat(alertesGestionPour(chauffeur)).isEmpty();

        // En service chez Yango sans autre chauffeur connu : la gestion est alertée.
        String enService = "car-" + UUID.randomUUID();
        parcRenvoie(StubsYango.vehicule(enService, "2007CI01", "Suzuki", "Dzire", "working"));
        changer("2007CI01").andExpect(status().isOk());
        assertThat(alertesGestionPour(chauffeur)).containsOnly("VEHICULE_PRIS_EN_SERVICE");

        // Un véhicule au garage se prend aussi : le statut Yango ne bloque rien.
        String garage = "car-" + UUID.randomUUID();
        parcRenvoie(StubsYango.vehicule(garage, "2006CI01", "Nissan", "Sunny", "repairing"));
        changer("2006CI01").andExpect(status().isOk());
        assertThat(vehiculesEnBase()).containsExactly(garage);
        assertThat(pushPour(chauffeur)).hasSize(3).allMatch(p -> p.startsWith("VEHICULE_CHANGE "));
    }

    /** Recherche texte de Yango : ne renvoie le véhicule que pour l'écriture exacte {@code texteChezYango}. */
    private void yangoNeTrouveQueSur(String texteChezYango, String vehicule) {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).atPriority(10)
                .willReturn(okJson(StubsYango.pageVehicules())));
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).atPriority(1)
                .withRequestBody(matchingJsonPath("$.query.text", equalTo(texteChezYango)))
                .willReturn(okJson(StubsYango.pageVehicules(vehicule))));
    }

    @Test
    void plaqueSansTiretsTrouveLaPlaqueAvecTiretsChezYango() throws Exception {
        String voiture = "car-" + UUID.randomUUID();
        yangoNeTrouveQueSur("AB-123-AB-01", StubsYango.vehicule(voiture, "AB-123-AB-01", "Toyota", "Yaris", "no_driver"));

        changer("AB123AB01").andExpect(status().isOk()).andExpect(jsonPath("$.immatriculation").value("AB-123-AB-01"));

        assertThat(vehiculesEnBase()).containsExactly(voiture);
    }

    @Test
    void plaqueAvecPonctuationTrouveLaPlaqueSansPonctuationChezYango() throws Exception {
        String voiture = "car-" + UUID.randomUUID();
        yangoNeTrouveQueSur("AB789EF01", StubsYango.vehicule(voiture, "AB789EF01", "Kia", "Rio", "no_driver"));

        changer("ab-789/ef 01").andExpect(status().isOk()).andExpect(jsonPath("$.immatriculation").value("AB789EF01"));

        assertThat(vehiculesEnBase()).containsExactly(voiture);
    }

    @Test
    void ponctuationInattendueChezYangoRetrouveeParLesChiffres() throws Exception {
        String voiture = "car-" + UUID.randomUUID();
        yangoNeTrouveQueSur("321", StubsYango.vehicule(voiture, "CD.321.EF.01", "Hyundai", "i10", "no_driver"));

        changer("CD-321-EF-01").andExpect(status().isOk());

        assertThat(vehiculesEnBase()).containsExactly(voiture);
    }

    @Test
    void copieLocaleDuParcConsulteeAvantYango() throws Exception {
        String voiture = "car-" + UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO vehicule_parc (yango_car_id, immatriculation, immatriculation_normalisee, marque,
                            modele, annee, statut, vu_le)
                        VALUES (:car, 'GH 456 IJ 01', 'GH456IJ01', 'Suzuki', 'Dzire', 2020, 'no_driver', now())
                        """).param("car", voiture).update();

        changer("GH-456-IJ-01").andExpect(status().isOk()).andExpect(jsonPath("$.marque").value("Suzuki"));

        assertThat(vehiculesEnBase()).containsExactly(voiture);
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(StubsYango.VEHICULES)));
    }

    @Test
    void liaisonRefuseeLAncienVehiculeEstRemis() throws Exception {
        String nouveau = "car-" + UUID.randomUUID();
        parcRenvoie(StubsYango.vehicule(nouveau, "2003CI01", "Kia", "Picanto", "no_driver"));
        YANGO.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).withQueryParam("car_id", equalTo(nouveau))
                .willReturn(aResponse().withStatus(400).withHeader("Content-Type", "application/json")
                        .withBody("{\"code\": \"car_not_found\", \"message\": \"Car not found\"}")));

        changer("2003CI01").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CHANGEMENT_VEHICULE_REFUSE"));

        YANGO.verify(putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)).withQueryParam("car_id", equalTo(ancien)));
        assertThat(vehiculesEnBase()).containsExactly(ancien);
        assertThat(pushPour(chauffeur)).isEmpty();
    }

    private static JwtRequestPostProcessor gestion(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "gestionnaire")).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private ResultActions affecter(UUID id, String plaque, String role) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.put("/api/v1/chauffeurs/{id}/vehicule", id).with(gestion(role))
                .contentType(MediaType.APPLICATION_JSON).content("{\"immatriculation\": \"" + plaque + "\"}"));
    }

    @Test
    void laGestionAffecteUnVehiculeAUnChauffeurQuiNEnAPas() throws Exception {
        String driver = "drv-" + UUID.randomUUID().toString().substring(0, 8);
        UUID sansVehicule = Donnees.chauffeur(jdbc, "BRONZE", driver, false);
        String voiture = "car-" + UUID.randomUUID();
        parcRenvoie(StubsYango.vehicule(voiture, "3001CI01", "Toyota", "Yaris", "no_driver"));

        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}/vehicule", sansVehicule).with(gestion("GESTIONNAIRE")))
                .andExpect(status().isNoContent());

        affecter(sansVehicule, "3001 CI 01", "GESTIONNAIRE").andExpect(status().isOk())
                .andExpect(jsonPath("$.immatriculation").value("3001CI01"));

        // Rien à détacher : une seule liaison, pour ce chauffeur.
        YANGO.verify(0, deleteRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .withQueryParam("driver_profile_id", equalTo(driver)));
        YANGO.verify(1, putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .withQueryParam("driver_profile_id", equalTo(driver)).withQueryParam("car_id", equalTo(voiture)));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}/vehicule", sansVehicule).with(gestion("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.marque").value("Toyota"));
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/{id}/historique", sansVehicule).with(gestion("ADMIN")))
                .andExpect(jsonPath("$.changementsVehicule[0].ancienneImmatriculation").doesNotExist())
                .andExpect(jsonPath("$.changementsVehicule[0].nouvelleImmatriculation").value("3001CI01"))
                .andExpect(jsonPath("$.changementsVehicule[0].origine").value("GESTION"));
        assertThat(jdbc.sql("SELECT utilisateur FROM audit_log WHERE action = 'CHANGEMENT_VEHICULE' AND entite = :e")
                .param("e", "chauffeur:" + sansVehicule).query(String.class).list()).containsExactly("gestionnaire");
        assertThat(pushPour(sansVehicule)).singleElement().asString()
                .startsWith("VEHICULE_AFFECTE ").contains("3001CI01", "Votre gestionnaire");
    }

    @Test
    void leChauffeurEstPlafonneSur24HeuresPasLaGestion() throws Exception {
        parcRenvoie(StubsYango.vehicule("car-a", "4001CI01", "Kia", "Rio", "no_driver"),
                StubsYango.vehicule("car-b", "4002CI01", "Kia", "Rio", "no_driver"));
        // Un changement de la gestion ne compte pas.
        affecter(chauffeur, "4002CI01", "GESTIONNAIRE").andExpect(status().isOk());
        for (int i = 0; i < 5; i++) {
            changer(i % 2 == 0 ? "4001CI01" : "4002CI01").andExpect(status().isOk());
        }
        int appels = liaisons().size();

        changer("4002CI01").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TROP_DE_CHANGEMENTS"));
        assertThat(liaisons()).hasSize(appels);
        assertThat(vehiculesEnBase()).containsExactly("car-a");

        affecter(chauffeur, "4002CI01", "GESTIONNAIRE").andExpect(status().isOk());

        // Le plus ancien des cinq sort de la fenêtre : un changement redevient possible, un seul.
        jdbc.sql("""
                        UPDATE changement_vehicule SET date = date - INTERVAL '25 hours' WHERE id = (
                            SELECT id FROM changement_vehicule WHERE chauffeur_id = :id AND origine = 'APPLICATION'
                             ORDER BY date LIMIT 1)
                        """).param("id", chauffeur).update();
        changer("4001CI01").andExpect(status().isOk());
        changer("4002CI01").andExpect(jsonPath("$.code").value("TROP_DE_CHANGEMENTS"));
    }

    @Test
    void laGestionChangeLeVehiculeDuChauffeur() throws Exception {
        String nouveau = "car-" + UUID.randomUUID();
        parcRenvoie(StubsYango.vehicule(nouveau, "3002CI01", "Kia", "Picanto", "no_driver"));

        affecter(chauffeur, "3002CI01", "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.immatriculation").value("3002CI01"));

        assertThat(liaisons()).extracting(r -> r.getMethod() + " " + r.queryParameter("car_id").firstValue())
                .containsExactly("DELETE " + ancien, "PUT " + nouveau);
        assertThat(vehiculesEnBase()).containsExactly(nouveau);
        assertThat(jdbc.sql("""
                        SELECT ancienne_immatriculation || ' ' || nouvelle_immatriculation || ' ' || origine
                          FROM changement_vehicule WHERE chauffeur_id = :id
                        """).param("id", chauffeur).query(String.class).list())
                .containsExactly("1000AB01 3002CI01 GESTION");
        assertThat(pushPour(chauffeur)).singleElement().asString().startsWith("VEHICULE_AFFECTE ");
    }

    @Test
    void affectationRefuseeEtReserveeALaGestion() throws Exception {
        parcRenvoie(StubsYango.vehicule(ancien, "1000AB01", "Kia", "Rio", "working"));

        affecter(chauffeur, "1000-AB-01", "GESTIONNAIRE").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DEJA_SON_VEHICULE"));
        affecter(chauffeur, "9999ZZ01", "GESTIONNAIRE").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VEHICULE_INCONNU"));
        affecter(UUID.randomUUID(), "1000AB01", "GESTIONNAIRE").andExpect(status().isNotFound());
        UUID sansProfil = jdbc.sql("""
                        INSERT INTO chauffeur (nom, prenom, telephone, niveau, retenue_autorisee)
                        VALUES ('Traoré', 'Ali', :tel, 'BRONZE', false) RETURNING id
                        """).param("tel", "+22501" + String.format("%08d", Math.abs(UUID.randomUUID().hashCode()) % 100_000_000))
                .query(UUID.class).single();
        affecter(sansProfil, "1000AB01", "GESTIONNAIRE").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFIL_YANGO_ABSENT"));
        affecter(chauffeur, "1000AB01", "SUPERVISEUR").andExpect(status().isForbidden());
        affecter(chauffeur, "1000AB01", "CHAUFFEUR").andExpect(status().isForbidden());

        YANGO.verify(0, putRequestedFor(urlPathEqualTo(StubsYango.LIAISON_VEHICULE)));
        assertThat(vehiculesEnBase()).containsExactly(ancien);
    }
}
