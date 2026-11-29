package ci.tmk.partenaire.support;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.stubbing.Scenario;

/**
 * Stubs de la Fleet API construits à partir des schémas documentés (section 3.2) : scénarios
 * {@code in_progress → success}, {@code fail}, 403, 429, 409 et coupure réseau.
 */
public final class StubsYango {

    public static final String TRANSACTIONS_V3 = "/v3/parks/driver-profiles/transactions";
    public static final String STATUT_V3 = "/v3/parks/driver-profiles/transactions/status";
    public static final String PROFILS = "/v1/parks/driver-profiles/list";
    public static final String VEHICULES = "/v1/parks/cars/list";
    public static final String LIAISON_VEHICULE = "/v1/parks/driver-profiles/car-bindings";
    public static final String CREATION_VEHICULE = "/v2/parks/vehicles/car";

    private StubsYango() {
    }

    public static String transaction(String id, int version, String statut) {
        return """
                {"id": "%s", "created_at": "2026-11-09T10:00:00+00:00", "status": "%s", "version": %d,
                 "event_id": "evt-%s"}
                """.formatted(id, statut, version, id);
    }

    public static String statut(String id, int version, String statut, String montant) {
        return """
                {"id": "%s", "park_id": "parc-test", "contractor_profile_id": "drv-1", "event_id": "evt-%s",
                 "latest_version": %d,
                 "version_info": {"version": %d, "created_at": "2026-11-09T10:00:05+00:00", "status": "%s",
                                  "amount": "%s", "status_description": null}}
                """.formatted(id, id, version, version, statut, montant);
    }

    public static String erreur(String code, String message) {
        return """
                {"code": "%s", "message": "%s"}
                """.formatted(code, message);
    }

    public static void transactionReponse(WireMockServer yango, String corps) {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).willReturn(okJson(corps)));
    }

    public static void transactionErreur(WireMockServer yango, int statut, String code, String message) {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).willReturn(aResponse()
                .withStatus(statut)
                .withHeader("Content-Type", "application/json")
                .withBody(erreur(code, message))));
    }

    public static void statutReponse(WireMockServer yango, String id, String corps) {
        yango.stubFor(get(urlPathEqualTo(STATUT_V3)).withQueryParam("id", equalTo(id)).willReturn(okJson(corps)));
    }

    /** Premier appel : coupure réseau ; appels suivants : réponse donnée. */
    public static void transactionApresCoupure(WireMockServer yango, String corps) {
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).inScenario("coupure")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER))
                .willSetStateTo("retabli"));
        yango.stubFor(post(urlPathEqualTo(TRANSACTIONS_V3)).inScenario("coupure")
                .whenScenarioStateIs("retabli")
                .willReturn(okJson(corps)));
    }

    public static String profil(String id, String prenom, String nom, String telephone, String workStatus,
                                String balance) {
        return """
                {"driver_profile": {"id": "%s", "first_name": "%s", "last_name": "%s", "phones": ["%s"],
                   "work_status": "%s", "work_rule_id": "regle-standard",
                   "created_date": "2026-01-15T08:00:00.000+0000", "updated_at": "2026-11-09T09:00:00+00:00",
                   "driver_license": {"number": "CI 123 456", "normalized_number": "CI123456"}},
                 "accounts": [{"id": "%s", "balance": "%s", "balance_limit": "-500.0000", "currency": "XOF"}],
                 "current_status": {"status": "free"},
                 "car": {"id": "car-%s", "brand": "Toyota", "model": "Corolla", "number": "1234AB01"}}
                """.formatted(id, prenom, nom, telephone, workStatus, id, balance, id);
    }

    /** Élément de {@code cars} (schéma {@code POST /v1/parks/cars/list}). */
    public static String vehicule(String id, String immatriculation, String marque, String modele, String statut) {
        return """
                {"id": "%s", "number": "%s", "brand": "%s", "model": "%s", "year": 2019, "color": "Белый",
                 "status": "%s", "category": ["econom"], "callsign": "%s"}
                """.formatted(id, immatriculation, marque, modele, statut, id);
    }

    /**
     * Corps de {@code GET /v2/parks/vehicles/car} (ADR 0031) : celui de la création, plus des champs que
     * l'application ne gère pas (VIN, équipements) et qui doivent repartir tels quels au {@code PUT}.
     */
    public static String detailVehicule(String immatriculation, String marque, String modele, String couleur,
                                        String transmission, String statut) {
        return """
                {"park_profile": {"callsign": "indicatif-1", "status": "%s", "amenities": ["wifi"],
                                  "is_park_property": true},
                 "vehicle_licenses": {"licence_plate_number": "%s", "registration_certificate": "RC-1"},
                 "vehicle_specifications": {"brand": "%s", "model": "%s", "color": "%s", "year": 2019,
                                            "transmission": "%s", "vin": "VIN123", "mileage": 42000}}
                """.formatted(statut, immatriculation, marque, modele, couleur, transmission);
    }

    public static String pageVehicules(String... vehicules) {
        return """
                {"cars": [%s], "total": %d, "limit": 100, "offset": 0}
                """.formatted(String.join(",", vehicules), vehicules.length);
    }

    public static String pageProfils(int total, String... profils) {
        return """
                {"driver_profiles": [%s], "total": %d, "limit": 500, "offset": 0,
                 "parks": [{"id": "parc-test"}]}
                """.formatted(String.join(",", profils), total);
    }
}
