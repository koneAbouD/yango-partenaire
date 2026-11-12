package ci.tmk.partenaire.application.usecases.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@AutoConfigureMockMvc
class NotificationsIT extends TestIntegration {

    @Autowired
    NotificationService notifications;

    @Autowired
    ConsulterNotificationsUseCase consultation;

    @Autowired
    EnvoyerNotificationsUseCase envoi;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    MockMvc mvc;

    @Test
    void miseEnFileRenduEtEnvoi() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        transaction.executeWithoutResult(s -> notifications.envoyer(
                Destinataire.chauffeur(chauffeur, "+2250701020304"), "RELANCE_J_MOINS_1",
                Set.of(Canal.PUSH, Canal.SMS), Map.of("montant", 5000L, "retenue", ""), "ref-1"));

        assertThat(envoi.executer()).isEqualTo(2);
        assertThat(envoi.executer()).isZero();
        assertThat(jdbc.sql("SELECT contenu FROM notification WHERE canal = 'SMS'").query(String.class).single())
                .startsWith("Rappel : 5 000 FCFA");
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE statut = 'ENVOYEE'").query(Long.class).single())
                .isEqualTo(2);
        assertThat(consultation.duChauffeur(chauffeur, 10)).singleElement()
                .satisfies(n -> assertThat(n.canal()).isEqualTo(Canal.PUSH));
    }

    @Test
    void gabaritAbsentIgnore() {
        transaction.executeWithoutResult(s -> notifications.envoyer(Destinataire.role("ADMIN"), "INCONNU",
                Set.of(Canal.SMS), Map.of(), null));
        assertThat(jdbc.sql("SELECT count(*) FROM notification").query(Long.class).single()).isZero();
    }

    @Test
    void alertesDuBackOfficeEtAppareilsDuChauffeur() throws Exception {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        String tel = Donnees.telephone(jdbc, chauffeur);
        transaction.executeWithoutResult(s -> notifications.alerter("ALERTE_YANGO", Map.of("motif", "Test"), null,
                "ADMIN"));
        UUID alerte = consultation.alertesNonLues(Set.of("ADMIN"), 10).getFirst().id();

        var admin = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mvc.perform(get("/api/v1/alertes").with(admin)).andExpect(jsonPath("$[0].contenu").value("Test"));
        mvc.perform(post("/api/v1/alertes/{id}/lue", alerte).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/alertes").with(admin)).andExpect(jsonPath("$.length()").value(0));

        var moi = jwt().jwt(j -> j.claim("telephone", tel)).authorities(new SimpleGrantedAuthority("ROLE_CHAUFFEUR"));
        mvc.perform(post("/api/v1/notifications/appareils").with(moi).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jetonPush\": \"fcm-123\", \"plateforme\": \"android\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/notifications").with(moi)).andExpect(status().isOk());
        assertThat(jdbc.sql("SELECT chauffeur_id FROM appareil WHERE jeton_push = 'fcm-123'").query(UUID.class).single())
                .isEqualTo(chauffeur);
    }
}
