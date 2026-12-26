package ci.tmk.partenaire.application.usecases.auth;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.auth.ResultatConnexion;
import ci.tmk.partenaire.application.domain.auth.SessionAppareil;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.TestIntegration;
import com.github.tomakehurst.wiremock.http.Fault;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Session d'appareil (ADR 0029) : le déverrouillage par code rouvre la session sans dépendre des délais de session
 * Keycloak ; rotation tolérante aux réponses perdues, révocation sur copie, autre téléphone, expiration, nouvelle
 * connexion, déconnexion et décision de la gestion.
 */
class SessionAppareilIT extends TestIntegration {

    private static final String JETONS = "/realms/vtc-manager/protocol/openid-connect/token";
    private static final String ADMIN = "/admin/realms/vtc-manager";
    private static final String CLIENT = "uuid-partenaire-backend";
    private static final String KEYCLOAK_ID = "kc-session-appareil";
    private static final String ROLES_CLIENT = ADMIN + "/users/" + KEYCLOAK_ID + "/role-mappings/clients/" + CLIENT;
    private static final String APPAREIL = "telephone-session-1";

    @Autowired
    ConnecterParTelephoneUseCase connexion;

    @Autowired
    RouvrirSessionAppareilUseCase reouverture;

    @Autowired
    DeconnecterUseCase deconnexion;

    @Autowired
    GererSessionsAppareilUseCase gestion;

    private String telephone;

    @BeforeEach
    void keycloak() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        telephone = Donnees.telephone(jdbc, chauffeur);
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", telephone).param("k", KEYCLOAK_ID).update();
        String charge = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"azp\": \"partenaire-admin\", \"sub\": \"" + KEYCLOAK_ID + "\"}").getBytes());
        String jwt = "eyJhbGciOiJub25lIn0." + charge + ".signature";
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=client_credentials"))
                .willReturn(okJson("{\"access_token\": \"jeton-admin\", \"expires_in\": 300}")));
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("token-exchange"))
                .willReturn(okJson("{\"access_token\": \"" + jwt + "\", \"refresh_token\": \"" + jwt
                        + "\", \"expires_in\": 300, \"refresh_expires_in\": 1800}")));
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/clients")).withQueryParam("clientId", equalTo("partenaire-backend"))
                .willReturn(okJson("[{\"id\": \"" + CLIENT + "\", \"clientId\": \"partenaire-backend\"}]")));
        YANGO.stubFor(get(urlPathEqualTo(ROLES_CLIENT)).willReturn(okJson("[]")));
        YANGO.stubFor(post(urlPathEqualTo(ROLES_CLIENT)).willReturn(aResponse().withStatus(204)));
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/clients/" + CLIENT + "/roles/CHAUFFEUR"))
                .willReturn(okJson("{\"id\": \"r-chauffeur\", \"name\": \"CHAUFFEUR\"}")));
        YANGO.stubFor(post(urlPathEqualTo("/realms/vtc-manager/protocol/openid-connect/logout"))
                .willReturn(aResponse().withStatus(204)));
    }

    private Jetons connecter(String appareilId) {
        jdbc.sql("INSERT INTO appareil_connu (telephone, appareil_id, valide_le, valide_par) VALUES (:t, :a, now(), 'test') "
                + "ON CONFLICT DO NOTHING").param("t", telephone).param("a", appareilId).update();
        ResultatConnexion r = connexion.executer(telephone, "203.0.113." + (appareilId.length() % 200), appareilId,
                "Android", false);
        assertThat(r).isInstanceOf(ResultatConnexion.Ouverte.class);
        return ((ResultatConnexion.Ouverte) r).jetons();
    }

    private SessionAppareil.MotifRevocation motif() {
        return gestion.lister(telephone).getFirst().motifRevocation();
    }

    @Test
    void connexionParNumeroEmetUnJetonDAppareilQuiRouvreLaSession() {
        Jetons ouverture = connecter(APPAREIL);
        assertThat(ouverture.jetonAppareil()).isNotBlank();

        Jetons rouverte = reouverture.executer(ouverture.jetonAppareil(), APPAREIL);

        assertThat(rouverte.jetonAcces()).isNotBlank();
        assertThat(rouverte.jetonAppareil()).isNotBlank().isNotEqualTo(ouverture.jetonAppareil());
        List<SessionAppareil> sessions = gestion.lister(telephone);
        assertThat(sessions).hasSize(1);
        assertThat(sessions.getFirst().revoqueeLe()).isNull();
        // Aucun jeton n'est conservé en clair.
        assertThat(jdbc.sql("SELECT count(*) FROM session_appareil WHERE empreinte_courante = :j OR empreinte_proposee = :j")
                .param("j", ouverture.jetonAppareil()).query(Long.class).single()).isZero();
    }

    /** Changement de realm (ADR 0040) : liens Keycloak purgés, le code d'accès suffit et le compte est recréé. */
    @Test
    void liensKeycloakPurgesLaSessionDAppareilRecreeLeCompte() {
        String jeton = connecter(APPAREIL).jetonAppareil();
        jdbc.sql("DELETE FROM compte_mobile").update();
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/users")).inScenario("bascule").whenScenarioStateIs(STARTED)
                .willReturn(okJson("[]")));
        YANGO.stubFor(post(urlPathEqualTo(ADMIN + "/users")).inScenario("bascule").willSetStateTo("cree")
                .willReturn(aResponse().withStatus(201)));
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/users")).inScenario("bascule").whenScenarioStateIs("cree")
                .willReturn(okJson("[{\"id\": \"" + KEYCLOAK_ID + "\"}]")));

        assertThat(reouverture.executer(jeton, APPAREIL).jetonAcces()).isNotBlank();

        YANGO.verify(1, postRequestedFor(urlPathEqualTo(ADMIN + "/users")));
        assertThat(jdbc.sql("SELECT keycloak_user_id FROM compte_mobile WHERE telephone = :t").param("t", telephone)
                .query(String.class).single()).isEqualTo(KEYCLOAK_ID);
        assertThat(gestion.lister(telephone).getFirst().revoqueeLe()).isNull();
    }

    @Test
    void reponsePerdueLeJetonCourantResteValable() {
        String j0 = connecter(APPAREIL).jetonAppareil();

        reouverture.executer(j0, APPAREIL); // réponse jamais reçue par le téléphone
        String j2 = reouverture.executer(j0, APPAREIL).jetonAppareil();
        String j3 = reouverture.executer(j2, APPAREIL).jetonAppareil();

        assertThat(j3).isNotBlank();
        assertThat(gestion.lister(telephone).getFirst().revoqueeLe()).isNull();
    }

    @Test
    void jetonRemplacePresenteDeNouveauRevoqueLaSession() {
        String j0 = connecter(APPAREIL).jetonAppareil();
        String j1 = reouverture.executer(j0, APPAREIL).jetonAppareil();
        String j2 = reouverture.executer(j1, APPAREIL).jetonAppareil(); // j1 devient courant, j0 est retiré

        assertThatThrownBy(() -> reouverture.executer(j0, APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class);
        assertThat(motif()).isEqualTo(SessionAppareil.MotifRevocation.REUTILISATION);
        // Le téléphone légitime perd aussi la session : la copie a pu servir.
        assertThatThrownBy(() -> reouverture.executer(j2, APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class);
    }

    @Test
    void jetonPresenteParUnAutreTelephoneRevoqueLaSession() {
        String j0 = connecter(APPAREIL).jetonAppareil();

        assertThatThrownBy(() -> reouverture.executer(j0, "autre-telephone"))
                .isInstanceOf(AuthentificationRefuseeException.class);

        assertThat(motif()).isEqualTo(SessionAppareil.MotifRevocation.AUTRE_APPAREIL);
    }

    @Test
    void sessionSansOuvertureDepuisTropLongtempsExpire() {
        String j0 = connecter(APPAREIL).jetonAppareil();
        jdbc.sql("UPDATE session_appareil SET expire_le = now() - interval '1 minute' WHERE telephone = :t")
                .param("t", telephone).update();

        assertThatThrownBy(() -> reouverture.executer(j0, APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class);

        assertThat(motif()).isEqualTo(SessionAppareil.MotifRevocation.EXPIREE);
    }

    @Test
    void nouvelleConnexionFermeLaSessionDeLAncienTelephone() {
        String ancien = connecter(APPAREIL).jetonAppareil();
        connecter("telephone-session-2");

        assertThatThrownBy(() -> reouverture.executer(ancien, APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class)
                .extracting(e -> ((AuthentificationRefuseeException) e).code()).isEqualTo("TELEPHONE_REMPLACE");
        // L'ancien téléphone n'est plus autorisé : sa reconnexion attendra le back-office (ADR 0042).
        assertThat(jdbc.sql("SELECT appareil_id FROM appareil_connu WHERE telephone = :t").param("t", telephone)
                .query(String.class).list()).containsExactly("telephone-session-2");

        List<SessionAppareil> sessions = gestion.lister(telephone);
        assertThat(sessions).hasSize(2);
        assertThat(sessions.get(1).motifRevocation()).isEqualTo(SessionAppareil.MotifRevocation.NOUVELLE_CONNEXION);
        assertThat(sessions.getFirst().revoqueeLe()).isNull();
    }

    @Test
    void compteDevenuInactifFermeLaSession() {
        String j0 = connecter(APPAREIL).jetonAppareil();
        jdbc.sql("UPDATE chauffeur SET statut = 'INACTIF' WHERE telephone = :t").param("t", telephone).update();

        assertThatThrownBy(() -> reouverture.executer(j0, APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class);

        assertThat(motif()).isEqualTo(SessionAppareil.MotifRevocation.COMPTE_INACTIF);
    }

    @Test
    void deconnexionEtRevocationParLaGestion() {
        Jetons j = connecter(APPAREIL);
        deconnexion.executer(j.jetonRafraichissement(), j.jetonAppareil());
        assertThat(motif()).isEqualTo(SessionAppareil.MotifRevocation.DECONNEXION);

        String nouveau = connecter(APPAREIL).jetonAppareil();
        gestion.revoquer(gestion.lister(telephone).getFirst().id(), "gestionnaire-test");

        assertThatThrownBy(() -> reouverture.executer(nouveau, APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class);
        SessionAppareil revoquee = gestion.lister(telephone).getFirst();
        assertThat(revoquee.motifRevocation()).isEqualTo(SessionAppareil.MotifRevocation.GESTION);
        assertThat(revoquee.revoqueePar()).isEqualTo("gestionnaire-test");
    }

    @Test
    void keycloakInjoignableLaSessionResteOuverte() {
        String j0 = connecter(APPAREIL).jetonAppareil();
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("token-exchange"))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        assertThatThrownBy(() -> reouverture.executer(j0, APPAREIL))
                .isInstanceOf(ServiceAuthentificationIndisponibleException.class);

        assertThat(gestion.lister(telephone).getFirst().revoqueeLe()).isNull();
    }

    @Test
    void jetonInconnuRefuse() {
        assertThatThrownBy(() -> reouverture.executer("inconnu", APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class);
    }
}
