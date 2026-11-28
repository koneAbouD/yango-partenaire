package ci.tmk.partenaire.interfaces.rest.avance;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class CreditApiIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    private static JwtRequestPostProcessor chauffeur(String telephone) {
        return jwt().jwt(j -> j.claim("preferred_username", telephone).claim("telephone", telephone))
                .authorities(new SimpleGrantedAuthority("ROLE_CHAUFFEUR"));
    }

    private static JwtRequestPostProcessor role(String role) {
        return jwt().jwt(j -> j.claim("preferred_username", "u." + role.toLowerCase()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void leChauffeurDemandeUneAvanceEtConsulteSaSituation() throws Exception {
        UUID id = Donnees.chauffeur(jdbc, "BRONZE");
        String tel = Donnees.telephone(jdbc, id);

        mvc.perform(post("/api/v1/avances").with(chauffeur(tel)).header("Idempotency-Key", "k-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"montant\": 4000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("DEMANDEE"))
                .andExpect(jsonPath("$.chauffeurId").value(id.toString()));
        mvc.perform(get("/api/v1/chauffeurs/moi/situation").with(chauffeur(tel)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plafond").value(10000))
                .andExpect(jsonPath("$.enAttente").value(4000))
                .andExpect(jsonPath("$.creditDisponible").value(6000));
        mvc.perform(get("/api/v1/avances/mes-avances").with(chauffeur(tel)))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(post("/api/v1/avances").with(chauffeur(tel))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"montant\": 7000}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CREDIT_INSUFFISANT"));
    }

    @Test
    void leChauffeurVoitSonVehiculeOu204SansVehicule() throws Exception {
        UUID id = Donnees.chauffeur(jdbc, "BRONZE");
        String tel = Donnees.telephone(jdbc, id);

        mvc.perform(get("/api/v1/chauffeurs/moi/vehicule").with(chauffeur(tel)))
                .andExpect(status().isNoContent());
        jdbc.sql("""
                        INSERT INTO vehicule (chauffeur_id, yango_car_id, immatriculation, marque, modele)
                        VALUES (:id, :car, '1234AB01', 'Toyota', 'Corolla')
                        """).param("id", id).param("car", "car-" + id).update();
        mvc.perform(get("/api/v1/chauffeurs/moi/vehicule").with(chauffeur(tel)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.immatriculation").value("1234AB01"))
                .andExpect(jsonPath("$.marque").value("Toyota"))
                .andExpect(jsonPath("$.modele").value("Corolla"));
    }

    @Test
    void unChauffeurNeVoitPasLaSituationDUnAutre() throws Exception {
        UUID moi = Donnees.chauffeur(jdbc, "BRONZE");
        UUID autre = Donnees.chauffeur(jdbc, "BRONZE");

        mvc.perform(get("/api/v1/chauffeurs/{id}/situation", autre).with(chauffeur(Donnees.telephone(jdbc, moi))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/chauffeurs/{id}/situation", autre).with(role("GESTIONNAIRE")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/chauffeurs/moi/situation").with(chauffeur("+2250000000000")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFIL_CHAUFFEUR_INTROUVABLE"));
    }

    @Test
    void fileDeValidationEtRefusParLeGestionnaire() throws Exception {
        UUID id = Donnees.chauffeur(jdbc, "BRONZE");
        mvc.perform(post("/api/v1/avances").with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"chauffeurId\": \"" + id + "\", \"montant\": 3000}"))
                .andExpect(status().isCreated());
        String avanceId = jdbc.sql("SELECT id FROM avance WHERE chauffeur_id = :c").param("c", id)
                .query(String.class).single();

        mvc.perform(get("/api/v1/avances").param("statut", "DEMANDEE").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$[0].id").value(avanceId));
        mvc.perform(post("/api/v1/avances/{id}/validation", avanceId).with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\": \"REFUSER\", \"motif\": \"Non\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REFUSEE"));
        mvc.perform(get("/api/v1/alertes").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$[0].gabarit").value("AVANCE_A_VALIDER"));
        mvc.perform(post("/api/v1/avances").with(role("PROSPECTEUR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"montant\": 1000}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void remboursementSansDetteRefuseEtTableauDeBordReserveALAdmin() throws Exception {
        UUID id = Donnees.chauffeur(jdbc, "BRONZE");
        mvc.perform(post("/api/v1/remboursements").with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chauffeurId\": \"" + id + "\", \"montant\": 1000}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TROP_PERCU"));
        mvc.perform(get("/api/v1/rapports/tableau-de-bord").with(role("GESTIONNAIRE"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/rapports/tableau-de-bord").with(role("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/dettes/en-retard").with(role("GESTIONNAIRE"))).andExpect(status().isOk());
    }

    @Test
    void validationContentieuxRemiseEtHistorique() throws Exception {
        UUID id = Donnees.chauffeur(jdbc, "BRONZE");
        String tel = Donnees.telephone(jdbc, id);
        mvc.perform(post("/api/v1/avances").with(chauffeur(tel))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"montant\": 2000}"))
                .andExpect(status().isCreated());
        String avanceId = jdbc.sql("SELECT id FROM avance WHERE chauffeur_id = :c").param("c", id)
                .query(String.class).single();

        mvc.perform(post("/api/v1/avances/{id}/validation", avanceId).with(role("GESTIONNAIRE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\": \"VALIDER\"}"))
                .andExpect(jsonPath("$.statut").value("RECHARGE_EN_COURS"));
        mvc.perform(get("/api/v1/avances/{id}", avanceId).with(chauffeur(tel)))
                .andExpect(jsonPath("$.montant").value(2000));
        mvc.perform(post("/api/v1/avances/{id}/contentieux", avanceId).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motif\": \"Injoignable\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        mvc.perform(post("/api/v1/avances/{id}/annulation", avanceId).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motif\": \"Erreur\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/v1/chauffeurs/moi/historique").with(chauffeur(tel)))
                .andExpect(jsonPath("$.avances.length()").value(1));
        mvc.perform(get("/api/v1/chauffeurs/{id}/historique", id).with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$.remboursements.length()").value(0));
        mvc.perform(get("/api/v1/chauffeurs/{id}/activite", id).param("du", "2026-11-01").param("au", "2026-11-30")
                        .with(chauffeur(tel)))
                .andExpect(status().isOk());
    }

    @Test
    void parametresCreditDuChauffeurParLAdministrateur() throws Exception {
        UUID id = Donnees.chauffeur(jdbc, "BRONZE");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/chauffeurs/{id}/credit", id).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plafondPersonnalise\": 25000, \"retenueAutorisee\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retenueAutorisee").value(true));
        mvc.perform(get("/api/v1/chauffeurs/{id}/situation", id).with(role("ADMIN")))
                .andExpect(jsonPath("$.plafond").value(25000))
                .andExpect(jsonPath("$.retenueAutomatiqueActive").value(true));
        mvc.perform(get("/api/v1/chauffeurs").param("niveau", "BRONZE").with(role("GESTIONNAIRE")))
                .andExpect(jsonPath("$.length()").value(1));
    }
}
