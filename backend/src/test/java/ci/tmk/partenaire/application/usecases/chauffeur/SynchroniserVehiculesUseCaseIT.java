package ci.tmk.partenaire.application.usecases.chauffeur;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.util.List;

import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import ci.tmk.partenaire.application.ports.persistence.VehiculeParcRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Copie locale des véhicules du parc (ADR 0021). */
class SynchroniserVehiculesUseCaseIT extends TestIntegration {

    @Autowired
    YangoFleetClient yango;

    @Autowired
    VehiculeParcRepository vehicules;

    @Autowired
    SyncEtatRepository syncEtat;

    @Autowired
    ExecuteurTransactionnel transaction;

    private SynchroniserVehiculesUseCase synchronisation;

    @BeforeEach
    void pagesDeDeux() {
        synchronisation = new SynchroniserVehiculesUseCase(yango, vehicules, syncEtat, transaction, 2,
                Clock.systemUTC());
    }

    private void page(int offset, int total, String... cars) {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES))
                .withRequestBody(matchingJsonPath("$.offset", equalTo(String.valueOf(offset))))
                .willReturn(okJson("""
                        {"cars": [%s], "total": %d, "limit": 2, "offset": %d}
                        """.formatted(String.join(",", cars), total, offset))));
    }

    private List<String> enBase() {
        return jdbc.sql("""
                        SELECT yango_car_id || ' ' || immatriculation_normalisee || ' ' || statut FROM vehicule_parc
                         ORDER BY yango_car_id
                        """).query(String.class).list();
    }

    @Test
    void toutesLesPagesSontLuesEtLesVehiculesDisparusRetires() {
        page(0, 3, StubsYango.vehicule("car-a", "AB-123-AB-01", "Toyota", "Yaris", "working"),
                StubsYango.vehicule("car-b", "1234 AB 01", "Kia", "Rio", "no_driver"));
        page(2, 3, StubsYango.vehicule("car-c", "123456 WW CI 01", "Suzuki", "Dzire", "repairing"));

        assertThat(synchronisation.executer()).isEqualTo(3);
        assertThat(enBase()).containsExactly("car-a AB123AB01 working", "car-b 1234AB01 no_driver",
                "car-c 123456WWCI01 repairing");
        // Lecture sans recherche texte : tout le parc.
        assertThat(YANGO.findAll(postRequestedFor(
                urlPathEqualTo(StubsYango.VEHICULES))).getFirst().getBodyAsString()).doesNotContain("\"text\"");

        // Le véhicule car-b a quitté le parc ; car-a a changé de statut.
        YANGO.resetMappings();
        page(0, 2, StubsYango.vehicule("car-a", "AB-123-AB-01", "Toyota", "Yaris", "not_working"),
                StubsYango.vehicule("car-c", "123456 WW CI 01", "Suzuki", "Dzire", "working"));
        synchronisation.executer();
        assertThat(enBase()).containsExactly("car-a AB123AB01 not_working", "car-c 123456WWCI01 working");
        assertThat(jdbc.sql("SELECT count(*) FROM sync_etat WHERE flux = 'VEHICULES'").query(Long.class).single())
                .isEqualTo(1);
    }

    @Test
    void yangoEnPanneRienNestRetire() {
        page(0, 1, StubsYango.vehicule("car-a", "AB123AB01", "Toyota", "Yaris", "working"));
        synchronisation.executer();

        YANGO.resetMappings();
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(aResponse().withStatus(403)
                .withHeader("Content-Type", "application/json").withBody("{\"code\": \"403\", \"message\": \"Forbidden\"}")));
        assertThatThrownBy(synchronisation::executer).isInstanceOf(YangoApiException.class);

        assertThat(enBase()).containsExactly("car-a AB123AB01 working");
        assertThat(jdbc.sql("SELECT derniere_erreur FROM sync_etat WHERE flux = 'VEHICULES'")
                .query(String.class).single()).contains("Forbidden");
    }
}
