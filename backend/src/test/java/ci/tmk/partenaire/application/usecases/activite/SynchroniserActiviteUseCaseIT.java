package ci.tmk.partenaire.application.usecases.activite;

import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.notContaining;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.activite.ActiviteJour;
import ci.tmk.partenaire.application.domain.activite.BilanActivite;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.TestIntegration;
import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.usecases.yango.GetEtatIntegrationUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SynchroniserActiviteUseCaseIT extends TestIntegration {

    private static final String COMMANDES = "/v1/parks/orders/list";
    private static final String TRANSACTIONS = "/v2/parks/transactions/list";

    @Autowired
    SynchroniserActiviteUseCase synchronisation;

    @Autowired
    GetActiviteUseCase activite;

    @Autowired
    GetEtatIntegrationUseCase syncEtat;

    private static String commande(String id, String driver, String statut, String fin, String prix) {
        return """
                {"id": "%s", "short_id": 1, "status": "%s", "created_at": "%s", "booked_at": "%s", "ended_at": "%s",
                 "price": "%s", "payment_method": "cash", "category": "econom",
                 "driver_profile": {"id": "%s", "name": "Awa Koné"}}
                """.formatted(id, statut, fin, fin, fin, prix, driver);
    }

    private static String transaction(String id, String driver, String categorie, String montant, String date) {
        return """
                {"id": "%s", "event_at": "%s", "category_id": "%s", "category_name": "x", "amount": "%s",
                 "currency_code": "XOF", "description": "", "driver_profile_id": "%s", "order_id": "o1"}
                """.formatted(id, date, categorie, montant, driver);
    }

    @Test
    void agregeLesCoursesEtLaMargePartenaireParJourneeDAbidjan() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE", "drv-act", false);
        jdbc.sql("INSERT INTO categorie_transaction_yango (id, nom, usage) VALUES ('partner_ride_fee', 'Commission', 'COMMISSION_PARC')")
                .update();
        // Page 1 de commandes avec curseur, page 2 vide de curseur.
        StringBuilder page1 = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            page1.append(i == 0 ? "" : ",").append(commande("o" + i, "drv-act", i < 48 ? "complete" : "cancelled",
                    "2026-11-08T10:00:00+00:00", "1500.0000"));
        }
        YANGO.stubFor(post(urlPathEqualTo(COMMANDES)).withRequestBody(notContaining("\"cursor\""))
                .willReturn(okJson("{\"orders\": [" + page1 + "], \"cursor\": \"page2\", \"limit\": 50}")));
        YANGO.stubFor(post(urlPathEqualTo(COMMANDES)).withRequestBody(equalToJson("{\"cursor\": \"page2\"}", true, true))
                .willReturn(okJson("{\"orders\": [" + commande("o-last", "drv-act", "complete",
                        "2026-11-08T23:30:00+00:00", "2000.0000") + "], \"cursor\": \"\", \"limit\": 50}")));
        YANGO.stubFor(post(urlPathEqualTo(TRANSACTIONS)).willReturn(okJson("{\"transactions\": ["
                + transaction("t1", "drv-act", "partner_ride_fee", "-150.0000", "2026-11-08T10:05:00+00:00") + ","
                + transaction("t2", "drv-act", "partner_ride_fee", "-200.0000", "2026-11-08T11:05:00+00:00") + ","
                + transaction("t3", "drv-act", "card", "1500.0000", "2026-11-08T11:05:00+00:00")
                + "], \"cursor\": \"\"}")));

        BilanActivite bilan = synchronisation.executer(
                Instant.parse("2026-11-08T00:00:00Z"), Instant.parse("2026-11-09T00:00:00Z"));
        // Rejouable : une seconde passe ne double rien.
        synchronisation.executer(Instant.parse("2026-11-08T00:00:00Z"), Instant.parse("2026-11-09T00:00:00Z"));

        assertThat(bilan.commandes()).isEqualTo(51);
        assertThat(bilan.transactions()).isEqualTo(3);
        ActiviteJour jour = activite.cumul(chauffeur, LocalDate.of(2026, 11, 8), LocalDate.of(2026, 11, 8));
        assertThat(jour.coursesTerminees()).isEqualTo(49);
        assertThat(jour.annulees()).isEqualTo(2);
        assertThat(jour.revenuBrut()).isEqualTo(48 * 1500 + 2000);
        assertThat(jour.margePartenaire()).isEqualTo(350);
        assertThat(activite.parJour(chauffeur, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))).hasSize(1);
        assertThat(syncEtat.flux(FluxSync.COMMANDES).dernierSucces()).isNotNull();
        assertThat(syncEtat.flux(FluxSync.TRANSACTIONS).dernierSucces()).isNotNull();
        YANGO.verify(postRequestedFor(urlPathEqualTo(COMMANDES)).withRequestBody(equalToJson("""
                {"query": {"park": {"id": "parc-test", "order": {"ended_at":
                  {"from": "2026-11-08T00:00Z", "to": "2026-11-09T00:00Z"}}}}, "limit": 50}
                """, true, true)));
    }
}
