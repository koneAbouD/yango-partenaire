package ci.tmk.partenaire.application.usecases.chauffeur;

import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import ci.tmk.partenaire.application.domain.chauffeur.BilanSynchronisation;
import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.usecases.yango.GetEtatIntegrationUseCase;
import ci.tmk.partenaire.application.exception.YangoApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.tomakehurst.wiremock.client.WireMock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class SynchroniserChauffeursUseCaseIT extends TestIntegration {

    @Autowired
    SynchroniserChauffeursUseCase synchronisation;

    @Autowired
    GetEtatIntegrationUseCase syncEtat;

    @Autowired
    ApplicationEvents evenements;

    private void stubProfils(String... profils) {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS))
                .willReturn(okJson(StubsYango.pageProfils(profils.length, profils))));
    }

    @Test
    void creeLesChauffeursEtLeurVehicule() {
        stubProfils(
                StubsYango.profil("drv-1", "Awa", "Koné", "+225 07 01 02 03 04", "working", "1500.0000"),
                StubsYango.profil("drv-2", "Yao", "Kouassi", "+2250505050505", "not_working", "0.0000"));

        BilanSynchronisation bilan = synchronisation.executer(true);

        assertThat(bilan.lus()).isEqualTo(2);
        assertThat(bilan.crees()).isEqualTo(2);
        Map<String, Object> awa = jdbc.sql("SELECT * FROM chauffeur WHERE yango_driver_id = 'drv-1'").query().singleRow();
        assertThat(awa).containsEntry("nom", "Koné")
                .containsEntry("telephone", "+2250701020304")
                .containsEntry("permis_normalise", "CI123456")
                .containsEntry("work_status_yango", "working")
                .containsEntry("solde_yango", 1500L)
                .containsEntry("niveau", "BRONZE")
                .containsEntry("retenue_autorisee", false);
        assertThat(jdbc.sql("SELECT count(*) FROM vehicule").query(Long.class).single()).isEqualTo(2);
        assertThat(syncEtat.flux(FluxSync.CHAUFFEURS).dernierSucces()).isNotNull();
    }

    @Test
    void seulLeVehiculeCourantEstConserve() throws Exception {
        String profil = StubsYango.profil("drv-v1", "Awa", "Koné", "+2250701020399", "working", "0.0000");
        stubProfils(profil);
        synchronisation.executer(true);

        // Premier véhicule d'un chauffeur importé : pas un changement.
        assertThat(changementsDe("drv-v1")).isEmpty();

        stubProfils(profil.replace("car-drv-v1", "car-neuve").replace("1234AB01", "5678CD01"));
        synchronisation.executer(true);
        assertThat(vehiculesDe("drv-v1")).containsExactly("car-neuve 5678CD01");
        // Changement fait chez Yango : il entre dans l'historique.
        assertThat(changementsDe("drv-v1")).containsExactly("1234AB01 -> 5678CD01 YANGO");

        // Synchronisation rejouée sans changement : rien de plus.
        synchronisation.executer(true);
        assertThat(changementsDe("drv-v1")).hasSize(1);

        ObjectNode sansVehicule = (ObjectNode) new ObjectMapper().readTree(profil);
        sansVehicule.remove("car");
        stubProfils(sansVehicule.toString());
        synchronisation.executer(true);
        assertThat(vehiculesDe("drv-v1")).isEmpty();
        assertThat(changementsDe("drv-v1")).containsExactly("5678CD01 -> - YANGO", "1234AB01 -> 5678CD01 YANGO");
        // Le chauffeur est prévenu de chaque changement fait chez Yango (ADR 0018), pas du premier véhicule.
        assertThat(pushDe("drv-v1")).containsExactlyInAnyOrder("VEHICULE_CHANGE", "VEHICULE_RETIRE");
    }

    private java.util.List<String> pushDe(String yangoDriverId) {
        return jdbc.sql("""
                        SELECT n.gabarit FROM notification n JOIN chauffeur c ON c.id::text = n.destinataire_id
                        WHERE c.yango_driver_id = :y AND n.canal = 'PUSH'
                        """).param("y", yangoDriverId).query(String.class).list();
    }

    private java.util.List<String> changementsDe(String yangoDriverId) {
        return jdbc.sql("""
                        SELECT coalesce(v.ancienne_immatriculation, '-') || ' -> ' || coalesce(v.nouvelle_immatriculation, '-')
                               || ' ' || v.origine
                        FROM changement_vehicule v JOIN chauffeur c ON c.id = v.chauffeur_id
                        WHERE c.yango_driver_id = :y ORDER BY v.date DESC, v.nouvelle_immatriculation NULLS FIRST
                        """).param("y", yangoDriverId).query(String.class).list();
    }

    private java.util.List<String> vehiculesDe(String yangoDriverId) {
        return jdbc.sql("""
                        SELECT v.yango_car_id || ' ' || v.immatriculation FROM vehicule v
                        JOIN chauffeur c ON c.id = v.chauffeur_id WHERE c.yango_driver_id = :y
                        """).param("y", yangoDriverId).query(String.class).list();
    }

    @Test
    void synchronisationRejouableEtIncrementale() {
        stubProfils(StubsYango.profil("drv-1", "Awa", "Koné", "+2250701020304", "working", "1500.0000"));
        synchronisation.executer(true);

        stubProfils(StubsYango.profil("drv-1", "Awa", "Koné", "+2250701020304", "working", "2500.0000"));
        BilanSynchronisation bilan = synchronisation.executer(false);

        assertThat(bilan.crees()).isZero();
        assertThat(bilan.modifies()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT solde_yango FROM chauffeur WHERE yango_driver_id = 'drv-1'").query(Long.class).single())
                .isEqualTo(2500L);
        // La seconde passe est incrémentale : filtre updated_at renseigné.
        YANGO.verify(1, postRequestedFor(urlPathEqualTo(StubsYango.PROFILS))
                .withRequestBody(matchingJsonPath("$.query.park.updated_at.from")));
        // updated_at n'est pas un DriverProfileField : la vraie API rejette la requête (400) s'il est projeté.
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(StubsYango.PROFILS))
                .withRequestBody(matchingJsonPath("$.fields.driver_profile", containing("updated_at"))));
    }

    @Test
    void passageEnFiredPublieChauffeurLicencieUneSeuleFois() {
        stubProfils(StubsYango.profil("drv-1", "Awa", "Koné", "+2250701020304", "working", "0.0000"));
        synchronisation.executer(true);
        assertThat(evenements.stream(ChauffeurLicencie.class)).isEmpty();

        stubProfils(StubsYango.profil("drv-1", "Awa", "Koné", "+2250701020304", "fired", "0.0000"));
        synchronisation.executer(false);
        synchronisation.executer(false);

        assertThat(evenements.stream(ChauffeurLicencie.class)).singleElement()
                .satisfies(e -> assertThat(e.yangoDriverId()).isEqualTo("drv-1"));
        assertThat(jdbc.sql("SELECT work_status_depuis IS NOT NULL FROM chauffeur WHERE yango_driver_id = 'drv-1'")
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void paginationParOffset() {
        String[] page1 = new String[500];
        for (int i = 0; i < 500; i++) {
            page1[i] = StubsYango.profil("drv-p" + i, "P", "N" + i, "+225" + i, "working", "0");
        }
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS))
                .withRequestBody(equalToJson("{\"offset\": 0}", true, true))
                .willReturn(okJson(StubsYango.pageProfils(501, page1))));
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS))
                .withRequestBody(equalToJson("{\"offset\": 500}", true, true))
                .willReturn(okJson(StubsYango.pageProfils(501,
                        StubsYango.profil("drv-last", "D", "Dernier", "+2250000", "working", "0")))));

        assertThat(synchronisation.executer(true).lus()).isEqualTo(501);
    }

    @Test
    void erreurYangoEstTraceeDansSyncEtat() {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS)).willReturn(WireMock.aResponse().withStatus(401)
                .withHeader("Content-Type", "application/json")
                .withBody(StubsYango.erreur("unauthorized", "Bad API key"))));

        assertThatThrownBy(() -> synchronisation.executer(true)).isInstanceOf(YangoApiException.class);
        assertThat(syncEtat.flux(FluxSync.CHAUFFEURS).derniereErreur()).isEqualTo("Bad API key");
    }
}
