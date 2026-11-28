package ci.tmk.partenaire.infrastructure.yango;

import static ci.tmk.partenaire.support.StubsYango.TRANSACTIONS_V3;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.delete;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;

import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.PageProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;
import ci.tmk.partenaire.application.domain.yango.RequeteProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.ResultatTransactionYango;
import ci.tmk.partenaire.application.domain.yango.SoldeYango;
import ci.tmk.partenaire.application.domain.yango.StatutTransactionYango;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.infrastructure.config.properties.YangoProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class HttpYangoFleetClientTest {

    private static final String JETON = "avance-3f2b8c1e5d4a4c3b9a8e7f6d5c4b3a21";

    @RegisterExtension
    static WireMockExtension yango = WireMockExtension.newInstance()
            .options(WireMockConfiguration.options().dynamicPort())
            .build();

    private YangoFleetClient client;

    @BeforeEach
    void creerClient() {
        var proprietes = new YangoProperties(yango.baseUrl(), "client-test", "cle-test", "parc-test",
                YangoProperties.Mode.API, "fr", Duration.ofSeconds(1), Duration.ofSeconds(2),
                new YangoProperties.Retry(3, Duration.ofMillis(5), 2.0, 0.5),
                new YangoProperties.Outbox(List.of(Duration.ofSeconds(5)), List.of(Duration.ofSeconds(10)), 5, 50),
                new YangoProperties.Synchronisation(500, Duration.ofMinutes(5), 500, false));
        client = new YangoClientConfig().httpYangoFleetClient(proprietes, new ObjectMapper(),
                CircuitBreakerRegistry.ofDefaults(), RateLimiterRegistry.ofDefaults());
    }

    @Test
    void rechargeEnvoieLeCorpsV3EtLesEnTetesDAuthentification() {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3))
                .willReturn(okJson(StubsYango.transaction("tx-1", 1, "in_progress"))));

        ResultatTransactionYango resultat = client.ecrireSurSolde(
                EcritureSoldeYango.recharge("drv-1", 5000, "Avance de recharge"), JETON);

        assertThat(resultat).isEqualTo(new ResultatTransactionYango("tx-1", 1, StatutTransactionYango.IN_PROGRESS, null));
        yango.verify(postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3))
                .withHeader("X-Client-ID", equalTo("client-test"))
                .withHeader("X-API-Key", equalTo("cle-test"))
                .withHeader("X-Idempotency-Token", equalTo(JETON))
                .withHeader("Accept-Language", equalTo("fr"))
                .withRequestBody(equalToJson("""
                        {"park_id": "parc-test", "contractor_profile_id": "drv-1", "amount": "5000",
                         "description": "Avance de recharge", "data": {"kind": "topup", "fee_amount": "0"}}
                        """)));
    }

    @Test
    void retenueEstNegativeEtProtegeeParBalanceMin() {
        // Scénario 5 : 2 000 retenus, plancher 1 000 → balance_min = 3 000.
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3))
                .willReturn(okJson(StubsYango.transaction("tx-2", 1, "success"))));

        client.ecrireSurSolde(EcritureSoldeYango.retenue("drv-1", 2000, 1000, "Retenue échéance"), JETON);

        yango.verify(postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3)).withRequestBody(equalToJson("""
                {"park_id": "parc-test", "contractor_profile_id": "drv-1", "amount": "-2000",
                 "description": "Retenue échéance", "condition": {"balance_min": "3000"},
                 "data": {"kind": "other", "reason": "Retenue échéance"}}
                """)));
    }

    @Test
    void parrainageTransmetParentEtFilleul() {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3))
                .willReturn(okJson(StubsYango.transaction("tx-3", 1, "success"))));

        client.ecrireSurSolde(new EcritureSoldeYango("drv-parrain", 2000,
                ci.tmk.partenaire.application.domain.yango.NatureTransaction.REFERAL, "Parrainage",
                null, new EcritureSoldeYango.Parrainage("drv-parrain", "drv-filleul", 50)), JETON);

        yango.verify(postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3)).withRequestBody(equalToJson("""
                {"park_id": "parc-test", "contractor_profile_id": "drv-parrain", "amount": "2000",
                 "description": "Parrainage",
                 "data": {"kind": "referal", "parent_driver_id": "drv-parrain", "child_driver_id": "drv-filleul",
                          "required_orders_count": 50}}
                """)));
    }

    @Test
    void reessaieSur429AvecLeMemeJeton() {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).inScenario("429")
                .whenScenarioStateIs(com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED)
                .willReturn(aResponse().withStatus(429).withBody(StubsYango.erreur("too_many_requests", "Limite")))
                .willSetStateTo("ok"));
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).inScenario("429").whenScenarioStateIs("ok")
                .willReturn(okJson(StubsYango.transaction("tx-4", 1, "success"))));

        ResultatTransactionYango resultat = client.ecrireSurSolde(EcritureSoldeYango.bonus("drv-1", 4000, "Bonus"), JETON);

        assertThat(resultat.statut()).isEqualTo(StatutTransactionYango.SUCCESS);
        yango.verify(2, postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3))
                .withHeader("X-Idempotency-Token", equalTo(JETON)));
    }

    @Test
    void ne_reessaiePasSur403EtSignaleLesDroitsInsuffisants() {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).willReturn(aResponse().withStatus(403)
                .withHeader("Content-Type", "application/json")
                .withBody(StubsYango.erreur("forbidden", "No access to transactions"))));

        assertThatThrownBy(() -> client.ecrireSurSolde(EcritureSoldeYango.recharge("drv-1", 5000, null), JETON))
                .isInstanceOfSatisfying(YangoApiException.class, e -> {
                    assertThat(e.droitsInsuffisants()).isTrue();
                    assertThat(e.transitoire()).isFalse();
                    assertThat(e.code()).isEqualTo("forbidden");
                });
        yango.verify(1, postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3)));
    }

    @Test
    void conflit409NonTransitoire() {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).willReturn(aResponse().withStatus(409)
                .withHeader("Content-Type", "application/json")
                .withBody(StubsYango.erreur("conflict", "Version conflict"))));

        assertThatThrownBy(() -> client.ecrireSurSolde(EcritureSoldeYango.recharge("drv-1", 5000, null), JETON))
                .isInstanceOfSatisfying(YangoApiException.class, e -> {
                    assertThat(e.statut()).isEqualTo(409);
                    assertThat(e.transitoire()).isFalse();
                });
        yango.verify(1, postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3)));
    }

    @Test
    void erreur500EpuiseLesTentativesPuisRemonteUneErreurTransitoire() {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> client.ecrireSurSolde(EcritureSoldeYango.recharge("drv-1", 5000, null), JETON))
                .isInstanceOfSatisfying(YangoApiException.class, e -> assertThat(e.transitoire()).isTrue());
        yango.verify(3, postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3))
                .withHeader("X-Idempotency-Token", equalTo(JETON)));
    }

    @Test
    void redirection308NestPasSuivie() {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).willReturn(aResponse().withStatus(308)
                .withHeader("Location", "https://ailleurs.example/v4")));

        assertThatThrownBy(() -> client.ecrireSurSolde(EcritureSoldeYango.recharge("drv-1", 5000, null), JETON))
                .isInstanceOfSatisfying(YangoApiException.class, e -> {
                    assertThat(e.code()).isEqualTo("URL_DEPLACEE");
                    assertThat(e.transitoire()).isFalse();
                });
        yango.verify(1, postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3)));
    }

    @Test
    void refuseUnJetonHorsBornes() {
        assertThatThrownBy(() -> client.ecrireSurSolde(EcritureSoldeYango.recharge("drv-1", 5000, null), "court"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void litLeStatutDUneTransaction() {
        yango.stubFor(get(urlPathEqualTo(StubsYango.STATUT_V3))
                .willReturn(okJson(StubsYango.statut("tx-1", 1, "success", "5000.0000"))));

        ResultatTransactionYango resultat = client.statutTransaction("drv-1", "tx-1", 1);

        assertThat(resultat.statut()).isEqualTo(StatutTransactionYango.SUCCESS);
        yango.verify(getRequestedFor(urlPathEqualTo(StubsYango.STATUT_V3))
                .withQueryParam("park_id", equalTo("parc-test"))
                .withQueryParam("contractor_profile_id", equalTo("drv-1"))
                .withQueryParam("id", equalTo("tx-1"))
                .withQueryParam("version", equalTo("1")));
    }

    @Test
    void litLeSoldeBloqueAvecLEnTeteParc() {
        yango.stubFor(get(urlPathEqualTo("/v1/parks/contractors/blocked-balance"))
                .withHeader("X-Park-ID", equalTo("parc-test"))
                .withQueryParam("contractor_id", equalTo("drv-1"))
                .willReturn(okJson("""
                        {"balance": "3000.0000", "blocked_balance": "500.0000",
                         "details": {"blocked_bonuses": "500.0000"}}
                        """)));

        SoldeYango solde = client.lireSolde("drv-1");

        assertThat(solde).isEqualTo(new SoldeYango(3000, 500));
        assertThat(solde.disponible()).isEqualTo(2500);
    }

    @Test
    void rechercheLesVehiculesDuParcParTexte() {
        yango.stubFor(post(urlPathEqualTo(StubsYango.VEHICULES)).willReturn(okJson(StubsYango.pageVehicules(
                StubsYango.vehicule("car-1", "1234AB01", "Toyota", "Corolla", "no_driver")))));

        List<VehiculeParcYango> vehicules = client.rechercherVehicules("1234AB01");

        assertThat(vehicules).containsExactly(
                new VehiculeParcYango("car-1", "1234AB01", "Toyota", "Corolla", 2019, "Белый", "no_driver"));
        yango.verify(postRequestedFor(urlPathEqualTo(StubsYango.VEHICULES)).withRequestBody(equalToJson("""
                {"query": {"park": {"id": "parc-test"}, "text": "1234AB01"},
                 "fields": {"car": ["id", "status", "brand", "model", "year", "color", "number"]},
                 "limit": 100, "offset": 0}
                """)));
    }

    @Test
    void detacheEtLieUnVehiculeParLesParametresDeRequete() {
        yango.stubFor(delete(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .willReturn(okJson("{}")));
        yango.stubFor(put(urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .willReturn(okJson("{}")));

        client.detacherVehicule("drv-1", "car-ancien");
        client.lierVehicule("drv-1", "car-neuf");

        yango.verify(deleteRequestedFor(
                        urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .withQueryParam("park_id", equalTo("parc-test"))
                .withQueryParam("driver_profile_id", equalTo("drv-1"))
                .withQueryParam("car_id", equalTo("car-ancien")));
        yango.verify(putRequestedFor(
                        urlPathEqualTo(StubsYango.LIAISON_VEHICULE))
                .withQueryParam("park_id", equalTo("parc-test"))
                .withQueryParam("driver_profile_id", equalTo("drv-1"))
                .withQueryParam("car_id", equalTo("car-neuf")));
    }

    @Test
    void listeLesProfilsAvecProjectionDesChamps() {
        yango.stubFor(post(urlPathEqualTo(StubsYango.PROFILS)).willReturn(okJson(StubsYango.pageProfils(1,
                StubsYango.profil("drv-1", "Awa", "Koné", "+225 07 01 02 03 04", "working", "1500.0000")))));

        PageProfilsChauffeurs page = client.listerProfilsChauffeurs(new RequeteProfilsChauffeurs(null, 500, 0));

        assertThat(page.total()).isEqualTo(1);
        ProfilChauffeurYango profil = page.profils().getFirst();
        assertThat(profil.yangoDriverId()).isEqualTo("drv-1");
        assertThat(profil.nom()).isEqualTo("Koné");
        assertThat(profil.permisNormalise()).isEqualTo("CI123456");
        assertThat(profil.solde()).isEqualTo(1500L);
        assertThat(profil.limiteSolde()).isEqualTo(-500L);
        assertThat(profil.currentStatus()).isEqualTo("free");
        assertThat(profil.creeLe()).isNotNull();
        assertThat(profil.vehicule().immatriculation()).isEqualTo("1234AB01");
        yango.verify(postRequestedFor(urlPathEqualTo(StubsYango.PROFILS)).withRequestBody(equalToJson("""
                {"query": {"park": {"id": "parc-test"}}, "limit": 500, "offset": 0}
                """, true, true)));
    }

    @Test
    void reglesDeTravailEtCategories() {
        yango.stubFor(get(urlPathEqualTo("/v1/parks/driver-work-rules")).withQueryParam("park_id", equalTo("parc-test"))
                .willReturn(okJson("""
                        {"rules": [{"id": "r1", "name": "Standard", "is_enabled": true},
                                   {"id": "r2", "name": "Platine", "is_enabled": false}]}
                        """)));
        yango.stubFor(post(urlPathEqualTo("/v2/parks/transactions/categories/list")).willReturn(okJson("""
                {"categories": [{"id": "partner_ride_fee", "name": "Commission partenaire", "group_id": "partner_fees",
                                 "group_name": "Commissions", "is_enabled": true, "is_creatable": false,
                                 "is_affecting_driver_balance": true}]}
                """)));

        assertThat(client.listerReglesTravail()).extracting("id", "actif")
                .containsExactly(org.assertj.core.groups.Tuple.tuple("r1", true), org.assertj.core.groups.Tuple.tuple("r2", false));
        assertThat(client.listerCategoriesTransactions()).singleElement()
                .satisfies(c -> assertThat(c.groupe()).isEqualTo("Commissions"));
    }

    @Test
    void creationDeProfilChauffeur() {
        yango.stubFor(post(urlPathEqualTo("/v2/parks/contractors/driver-profile"))
                .willReturn(okJson("{\"contractor_profile_id\": \"drv-nouveau\"}")));
        var profil = new ci.tmk.partenaire.application.domain.prospection.ProfilChauffeurACreer("Awa", "Koné",
                "+2250701020304", "civ", "CI123456", java.time.LocalDate.of(2020, 1, 15),
                java.time.LocalDate.of(2030, 1, 15), java.time.LocalDate.of(1990, 5, 2), null,
                java.time.LocalDate.of(2026, 11, 12), "regle-bienvenue", "0");

        assertThat(client.creerProfilChauffeur(profil, JETON)).isEqualTo("drv-nouveau");

        yango.verify(postRequestedFor(urlPathEqualTo("/v2/parks/contractors/driver-profile"))
                .withHeader("X-Idempotency-Token", equalTo(JETON))
                .withHeader("X-Park-ID", equalTo("parc-test"))
                .withRequestBody(equalToJson("""
                        {"account": {"balance_limit": "0", "work_rule_id": "regle-bienvenue",
                                     "block_orders_on_balance_below_limit": true},
                         "order_provider": {"platform": true, "partner": true},
                         "person": {"full_name": {"first_name": "Awa", "last_name": "Koné"},
                                    "contact_info": {"phone": "+2250701020304"},
                                    "driver_license": {"country": "civ", "number": "CI123456",
                                                       "issue_date": "2020-01-15", "expiry_date": "2030-01-15",
                                                       "birth_date": "1990-05-02"}},
                         "profile": {"hire_date": "2026-11-12"}}
                        """)));
    }

    @Test
    void modificationDuProfilNeRemplaceQueLesChampsSaisis() {
        String chemin = "/v2/parks/contractors/driver-profile";
        yango.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlPathEqualTo(chemin)).willReturn(okJson("""
                {"account": {"balance_limit": "0", "work_rule_id": "regle-or", "payment_service_id": "ps-1"},
                 "order_provider": {"platform": true, "partner": true},
                 "person": {"full_name": {"first_name": "Awa", "last_name": "Kone", "middle_name": "M"},
                            "contact_info": {"phone": "+2250701020304", "email": "a@b.ci"},
                            "driver_license": {"country": "civ", "number": "CI1", "issue_date": "2020-01-15",
                                               "expiry_date": "2030-01-15", "birth_date": "1990-05-02"}},
                 "profile": {"hire_date": "2026-01-15", "work_status": "working"}}
                """)));
        yango.stubFor(com.github.tomakehurst.wiremock.client.WireMock.put(urlPathEqualTo(chemin)).willReturn(okJson("{}")));

        client.modifierProfilChauffeur("drv-1", new ci.tmk.partenaire.application.domain.chauffeur.ModificationChauffeur(
                null, "Koné", "+2250505050505", null, null, null, java.time.LocalDate.of(2031, 3, 1), null,
                java.time.LocalDate.of(2015, 6, 1)));

        yango.verify(com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor(urlPathEqualTo(chemin))
                .withQueryParam("contractor_profile_id", equalTo("drv-1"))
                .withHeader("X-Park-ID", equalTo("parc-test"))
                .withRequestBody(equalToJson("""
                        {"account": {"balance_limit": "0", "work_rule_id": "regle-or", "payment_service_id": "ps-1"},
                         "order_provider": {"platform": true, "partner": true},
                         "person": {"full_name": {"first_name": "Awa", "last_name": "Koné", "middle_name": "M"},
                                    "contact_info": {"phone": "+2250505050505", "email": "a@b.ci"},
                                    "driver_license": {"country": "civ", "number": "CI1", "issue_date": "2020-01-15",
                                                       "expiry_date": "2031-03-01", "birth_date": "1990-05-02"},
                                    "driver_license_experience": {"total_since_date": "2015-06-01"}},
                         "profile": {"hire_date": "2026-01-15", "work_status": "working"}}
                        """)));
    }

    @Test
    void modificationVideNAppellePasYango() {
        client.modifierProfilChauffeur("drv-1", new ci.tmk.partenaire.application.domain.chauffeur.ModificationChauffeur(
                null, null, null, null, null, null, null, null, null));
        assertThat(yango.getAllServeEvents()).isEmpty();
    }

    @Test
    void dateAvecDecalageSansDeuxPoints() {
        assertThat(HttpYangoFleetClient.date("2026-01-15T08:00:00.000+0000")).isNotNull();
        assertThat(HttpYangoFleetClient.date("pas une date")).isNull();
    }
}
