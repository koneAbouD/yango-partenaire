package ci.tmk.partenaire.application.usecases.auth;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.notContaining;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.auth.ResultatConnexion;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.ServiceAuthentificationIndisponibleException;
import ci.tmk.partenaire.application.exception.TropDeTentativesException;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.http.Fault;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Authentification par le backend (ADR 0013) : Keycloak et WhatsApp Cloud API simulés par WireMock. */
class AuthentificationIT extends TestIntegration {

    private static final String JETONS = "/realms/vtc-manager/protocol/openid-connect/token";
    private static final String ADMIN = "/admin/realms/vtc-manager";
    private static final String WHATSAPP = "/v21.0/100200300/messages";
    private static final String KEYCLOAK_ID = "kc-chauffeur-1";
    /** Adresse de test (TEST-NET-2), une par scénario au besoin. */
    private static final String IP = "198.51.100.7";
    private static final String CLIENT = "uuid-partenaire-backend";
    private static final String ROLES_CLIENT = ADMIN + "/users/" + KEYCLOAK_ID + "/role-mappings/clients/" + CLIENT;

    @Autowired
    DemanderCodeOtpUseCase demande;

    @Autowired
    VerifierCodeOtpUseCase verification;

    @Autowired
    ConnecterUseCase connexion;

    @Autowired
    ConnecterParTelephoneUseCase connexionTelephone;

    @Autowired
    RafraichirJetonsUseCase rafraichissement;

    @Autowired
    DeconnecterUseCase deconnexion;

    @Autowired
    DefinirMotDePasseUseCase motDePasse;

    @Autowired
    ObjectMapper mapper;

    private String telephone;

    @BeforeEach
    void keycloakEtWhatsApp() {
        UUID chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        telephone = Donnees.telephone(jdbc, chauffeur);
        YANGO.stubFor(post(urlPathEqualTo(WHATSAPP)).willReturn(okJson("{\"messages\": [{\"id\": \"wamid.1\"}]}")));
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=client_credentials"))
                .willReturn(okJson("{\"access_token\": \"jeton-admin\", \"expires_in\": 300}")));
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("token-exchange"))
                .willReturn(okJson(jetons("partenaire-admin"))));
        // Rôles du client Partenaire dans le realm partagé avec VTC Manager.
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/clients")).withQueryParam("clientId", equalTo("partenaire-backend"))
                .willReturn(okJson("[{\"id\": \"" + CLIENT + "\", \"clientId\": \"partenaire-backend\"}]")));
        YANGO.stubFor(get(urlPathEqualTo(ROLES_CLIENT)).willReturn(okJson("[]")));
        YANGO.stubFor(post(urlPathEqualTo(ROLES_CLIENT)).willReturn(aResponse().withStatus(204)));
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/clients/" + CLIENT + "/roles/CHAUFFEUR"))
                .willReturn(okJson("{\"id\": \"r-chauffeur\", \"name\": \"CHAUFFEUR\"}")));
    }

    private static final String APPAREIL = "appareil-test-1";

    /** Connexion depuis un téléphone déjà validé pour ce numéro : la session s'ouvre directement. */
    private Jetons connecter(String numero, String ip) {
        String normalise = Telephones.normaliserIvoirien(numero);
        if (normalise != null) {
            jdbc.sql("INSERT INTO appareil_connu (telephone, appareil_id, valide_le, valide_par) VALUES (:t, :a, now(), 'test') "
                    + "ON CONFLICT DO NOTHING").param("t", normalise).param("a", APPAREIL).update();
        }
        ResultatConnexion resultat = connexionTelephone.executer(numero, ip, APPAREIL, "Android", false);
        assertThat(resultat).isInstanceOf(ResultatConnexion.Ouverte.class);
        return ((ResultatConnexion.Ouverte) resultat).jetons();
    }

    private String jetons(String azp) {
        String charge = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"azp\": \"" + azp + "\", \"sub\": \"" + KEYCLOAK_ID + "\"}").getBytes());
        String jwt = "eyJhbGciOiJub25lIn0." + charge + ".signature";
        return "{\"access_token\": \"" + jwt + "\", \"refresh_token\": \"" + jwt + "\", \"expires_in\": 300, "
                + "\"refresh_expires_in\": 0, \"token_type\": \"Bearer\"}";
    }

    /** Code reçu par WhatsApp : paramètre du corps du modèle. */
    private String dernierCodeEnvoye() throws Exception {
        var envois = YANGO.findAll(postRequestedFor(urlPathEqualTo(WHATSAPP)));
        JsonNode message = mapper.readTree(envois.getLast().getBodyAsString());
        return message.at("/template/components/0/parameters/0/text").asText();
    }

    @Test
    void premiereConnexionParCodeCreeLeCompteKeycloakEtEmetLesJetons() throws Exception {
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/users")).inScenario("compte").whenScenarioStateIs("Started")
                .willReturn(okJson("[]")).willSetStateTo("cree"));
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/users")).inScenario("compte").whenScenarioStateIs("cree")
                .willReturn(okJson("[{\"id\": \"" + KEYCLOAK_ID + "\"}]")));
        YANGO.stubFor(post(urlPathEqualTo(ADMIN + "/users")).willReturn(aResponse().withStatus(201)));

        demande.executer(telephone.substring(4)); // saisie locale « 07… »
        String code = dernierCodeEnvoye();
        Jetons jetons = verification.executer(telephone, code);

        assertThat(code).matches("[0-9]{6}");
        assertThat(jetons.jetonAcces()).isNotBlank();
        YANGO.verify(postRequestedFor(urlPathEqualTo(WHATSAPP))
                .withHeader("Authorization", equalTo("Bearer jeton-whatsapp-test"))
                .withRequestBody(matchingJsonPath("$.to", equalTo(telephone.substring(1))))
                .withRequestBody(matchingJsonPath("$.template.name", equalTo("otp_login")))
                .withRequestBody(matchingJsonPath("$.template.components[1].sub_type", equalTo("url"))));
        // Nom d'utilisateur au format de VTC Manager (indicatif sans « + »), courriel synthétique comme VTC.
        String nomUtilisateur = telephone.substring(1);
        assertThat(YANGO.findAll(getRequestedFor(urlPathEqualTo(ADMIN + "/users"))))
                .allSatisfy(r -> assertThat(r.getUrl()).contains("username=" + nomUtilisateur));
        YANGO.verify(postRequestedFor(urlPathEqualTo(ADMIN + "/users"))
                .withRequestBody(matchingJsonPath("$.username", equalTo(nomUtilisateur)))
                .withRequestBody(matchingJsonPath("$.email", equalTo(nomUtilisateur + "@chauffeur.tmk.local")))
                .withRequestBody(matchingJsonPath("$.emailVerified", equalTo("true"))));
        YANGO.verify(postRequestedFor(urlPathEqualTo(ROLES_CLIENT))
                .withRequestBody(equalToJson("[{\"id\": \"r-chauffeur\", \"name\": \"CHAUFFEUR\"}]")));
        YANGO.verify(postRequestedFor(urlPathEqualTo(JETONS))
                .withRequestBody(containing("client_id=partenaire-admin"))
                .withRequestBody(containing("requested_subject=" + KEYCLOAK_ID))
                .withRequestBody(notContaining("audience=")));
        assertThat(jdbc.sql("SELECT keycloak_user_id FROM compte_mobile WHERE telephone = :t").param("t", telephone)
                .query(String.class).single()).isEqualTo(KEYCLOAK_ID);
        // Le code ne peut servir qu'une fois, et seule son empreinte est en base.
        assertThatThrownBy(() -> verification.executer(telephone, code)).isInstanceOf(AuthentificationRefuseeException.class);
        assertThat(jdbc.sql("SELECT empreinte FROM code_otp").query(String.class).list()).noneMatch(e -> e.contains(code));
    }

    @Test
    void compteDejaLieSansCreationNiRoleEnDouble() throws Exception {
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", telephone).param("k", KEYCLOAK_ID).update();
        YANGO.stubFor(get(urlPathEqualTo(ROLES_CLIENT))
                .willReturn(okJson("[{\"id\": \"r-chauffeur\", \"name\": \"CHAUFFEUR\"}]")));

        demande.executer(telephone);
        verification.executer(telephone, dernierCodeEnvoye());

        YANGO.verify(0, postRequestedFor(urlPathEqualTo(ADMIN + "/users")));
        YANGO.verify(0, getRequestedFor(urlPathEqualTo(ADMIN + "/users")));
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(ROLES_CLIENT)));
    }

    @Test
    void numeroInconnuReponseNeutreSansEnvoi() {
        demande.executer("0799999999");

        YANGO.verify(0, postRequestedFor(urlPathEqualTo(WHATSAPP)));
        assertThatThrownBy(() -> verification.executer("0799999999", "123456"))
                .isInstanceOf(AuthentificationRefuseeException.class);
    }

    @Test
    void plafondDEnvoisParHeure() {
        for (int i = 0; i < 5; i++) {
            demande.executer(telephone);
        }
        assertThatThrownBy(() -> demande.executer(telephone))
                .isInstanceOf(ExceptionMetier.class).hasMessageContaining("Trop de demandes");
        assertThatThrownBy(() -> demande.executer("12"))
                .isInstanceOf(ExceptionMetier.class).extracting(e -> ((ExceptionMetier) e).code())
                .isEqualTo("TELEPHONE_INVALIDE");
    }

    @Test
    void codeFauxDecompteJusquALInvalidationEtCodeExpire() throws Exception {
        demande.executer(telephone);
        String bon = dernierCodeEnvoye();
        String faux = bon.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> verification.executer(telephone, faux))
                    .isInstanceOf(AuthentificationRefuseeException.class).hasMessage("Code incorrect.");
        }
        assertThatThrownBy(() -> verification.executer(telephone, bon))
                .isInstanceOf(AuthentificationRefuseeException.class).hasMessageContaining("expiré");

        demande.executer(telephone);
        String nouveau = dernierCodeEnvoye();
        jdbc.sql("UPDATE code_otp SET expire_le = now() - interval '1 second' WHERE NOT consomme").update();
        assertThatThrownBy(() -> verification.executer(telephone, nouveau))
                .isInstanceOf(AuthentificationRefuseeException.class).hasMessageContaining("expiré");
    }

    @Test
    void chauffeurConnuSeConnecteParSonSeulNumeroSansAppelYango() {
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", telephone).param("k", KEYCLOAK_ID).update();

        Jetons jetons = connecter(telephone.substring(4), IP);

        assertThat(jetons.jetonAcces()).isNotBlank();
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(StubsYango.PROFILS)));
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(WHATSAPP)));
        YANGO.verify(postRequestedFor(urlPathEqualTo(JETONS)).withRequestBody(containing("requested_subject=" + KEYCLOAK_ID)));
    }

    @Test
    void compteAuVraiPrenomJamaisModifie() {
        // Compte partagé avec VTC Manager, au vrai prénom : Partenaire n'y touche pas.
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", telephone).param("k", KEYCLOAK_ID).update();
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID))
                .willReturn(okJson("{\"id\": \"" + KEYCLOAK_ID + "\", \"firstName\": \"Aïcha\", \"lastName\": \"Koné\"}")));

        connecter(telephone, IP);

        YANGO.verify(0, putRequestedFor(urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID)));
    }

    @Test
    void prospecteurSeConnecteParSonSeulNumeroSansAppelYango() {
        String numero = "+22505" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone) VALUES (:id, 'Inza Bamba', :t)")
                .param("id", UUID.randomUUID()).param("t", numero).update();
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", numero).param("k", KEYCLOAK_ID).update();
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/clients/" + CLIENT + "/roles/PROSPECTEUR"))
                .willReturn(okJson("{\"id\": \"r-prospecteur\", \"name\": \"PROSPECTEUR\"}")));
        // Compte créé autrefois avec le prénom par défaut « Chauffeur ».
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID)).willReturn(okJson("""
                {"id": "%s", "username": "%s", "firstName": "Chauffeur", "lastName": "Inza Bamba",
                 "email": "x@chauffeur.tmk.local", "enabled": true}
                """.formatted(KEYCLOAK_ID, numero.substring(1)))));
        YANGO.stubFor(put(urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID)).willReturn(aResponse().withStatus(204)));

        Jetons jetons = connecter(numero, IP);

        assertThat(jetons.jetonAcces()).isNotBlank();
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(StubsYango.PROFILS)));
        YANGO.verify(postRequestedFor(urlPathEqualTo(ROLES_CLIENT))
                .withRequestBody(equalToJson("[{\"id\": \"r-prospecteur\", \"name\": \"PROSPECTEUR\"}]")));
        // Le vrai prénom remplace « Chauffeur », le reste du compte est renvoyé tel quel.
        YANGO.verify(putRequestedFor(urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID))
                .withRequestBody(matchingJsonPath("$.firstName", equalTo("Inza")))
                .withRequestBody(matchingJsonPath("$.lastName", equalTo("Bamba")))
                .withRequestBody(matchingJsonPath("$.email", equalTo("x@chauffeur.tmk.local"))));
    }

    @Test
    void chauffeurAbsentDeLaBaseImporteDepuisYangoALaConnexion() {
        String local = "07" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
        String numero = "+225" + local;
        String yangoId = "drv-" + UUID.randomUUID();
        // La recherche texte de Yango est large : un profil voisin ne doit pas être importé.
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS))
                .withRequestBody(matchingJsonPath("$.query.text", equalTo(numero)))
                .willReturn(okJson(StubsYango.pageProfils(2,
                        StubsYango.profil(yangoId, "Awa", "Koné", numero, "working", "0.0000"),
                        StubsYango.profil("drv-" + UUID.randomUUID(), "Autre", "Profil", "+2250100000000", "working",
                                "0.0000")))));
        YANGO.stubFor(get(urlPathEqualTo(ADMIN + "/users")).willReturn(okJson("[{\"id\": \"" + KEYCLOAK_ID + "\"}]")));

        Jetons jetons = connecter(local, IP);

        assertThat(jetons.jetonAcces()).isNotBlank();
        assertThat(jdbc.sql("SELECT count(*) FROM chauffeur WHERE yango_driver_id = :y").param("y", yangoId)
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM chauffeur WHERE telephone = '+2250100000000'")
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT keycloak_user_id FROM compte_mobile WHERE telephone = :t").param("t", numero)
                .query(String.class).single()).isEqualTo(KEYCLOAK_ID);
    }

    @Test
    void numeroSansChauffeurNiProspecteurRefuse() {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS)).willReturn(okJson(StubsYango.pageProfils(0))));

        assertThatThrownBy(() -> connecter("0598765432", IP))
                .isInstanceOf(AuthentificationRefuseeException.class)
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("COMPTE_INCONNU");
        assertThatThrownBy(() -> connecter("12", IP))
                .isInstanceOf(ExceptionMetier.class)
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("TELEPHONE_INVALIDE");
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(JETONS)).withRequestBody(containing("token-exchange")));
    }

    @Test
    void plafondParNumeroSansAppelYangoAuDela() {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS)).willReturn(okJson(StubsYango.pageProfils(0))));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> connecter("0598760001", "198.51.100.11"))
                    .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("COMPTE_INCONNU");
        }
        assertThatThrownBy(() -> connecter("05 98 76 00 01", "198.51.100.12"))
                .isInstanceOf(TropDeTentativesException.class)
                .hasMessageContaining("15 minutes");
        // Le sixième essai n'a pas interrogé Yango : une rafale ne consomme pas le quota.
        YANGO.verify(5, postRequestedFor(urlPathEqualTo(StubsYango.PROFILS)));
        // Un autre numéro depuis la même adresse reste possible.
        assertThatThrownBy(() -> connecter("0598760002", "198.51.100.11"))
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("COMPTE_INCONNU");
    }

    @Test
    void plafondParAdresseMemePourUnVraiChauffeur() {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS)).willReturn(okJson(StubsYango.pageProfils(0))));
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", telephone).param("k", KEYCLOAK_ID).update();

        for (int i = 0; i < 20; i++) {
            String numero = "059876%04d".formatted(100 + i);
            assertThatThrownBy(() -> connecter(numero, "198.51.100.20"))
                    .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("COMPTE_INCONNU");
        }
        assertThatThrownBy(() -> connecter(telephone, "198.51.100.20"))
                .isInstanceOf(TropDeTentativesException.class);
        assertThat(connecter(telephone, "198.51.100.21").jetonAcces()).isNotBlank();
    }

    @Test
    void tentativesHorsFenetreNeComptentPlus() {
        jdbc.sql("INSERT INTO compte_mobile (telephone, keycloak_user_id) VALUES (:t, :k)")
                .param("t", telephone).param("k", KEYCLOAK_ID).update();
        for (int i = 0; i < 5; i++) {
            jdbc.sql("INSERT INTO tentative_connexion (telephone, ip, date) VALUES (:t, :ip, now() - interval '20 minutes')")
                    .param("t", telephone).param("ip", "198.51.100.30").update();
        }

        assertThat(connecter(telephone, "198.51.100.30").jetonAcces()).isNotBlank();
        // Les anciennes lignes sont purgées : seule la tentative du jour reste.
        assertThat(jdbc.sql("SELECT count(*) FROM tentative_connexion WHERE telephone = :t").param("t", telephone)
                .query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void yangoInjoignableALaConnexionChauffeur() {
        YANGO.stubFor(post(urlPathEqualTo(StubsYango.PROFILS)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        assertThatThrownBy(() -> connecter("0598765431", IP))
                .isInstanceOf(ServiceAuthentificationIndisponibleException.class);
    }

    @Test
    void connexionParMotDePasseAvecLeNumeroCommeIdentifiant() {
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=password"))
                .willReturn(okJson(jetons("partenaire-backend"))));

        assertThat(connexion.executer("07 01 02 03 04", "MotDePasse-1").jetonAcces()).isNotBlank();

        YANGO.verify(postRequestedFor(urlPathEqualTo(JETONS))
                .withRequestBody(containing("client_id=partenaire-backend"))
                .withRequestBody(containing("username=2250701020304"))
                .withRequestBody(containing("offline_access")));
    }

    private static String jwt(String charge) {
        return "eyJhbGciOiJub25lIn0." + Base64.getUrlEncoder().withoutPadding().encodeToString(charge.getBytes())
                + ".signature";
    }

    private static String reponseJetons(String charge) {
        return "{\"access_token\": \"" + jwt(charge) + "\", \"refresh_token\": \"" + jwt(charge)
                + "\", \"expires_in\": 300}";
    }

    /** Un mot de passe contournerait la validation du téléphone et survivrait à un changement de numéro (ADR 0037). */
    @Test
    void motDePasseRefuseAuxComptesMobilesAccepteALaGestion() {
        String logout = "/realms/vtc-manager/protocol/openid-connect/logout";
        YANGO.stubFor(post(urlPathEqualTo(logout)).willReturn(aResponse().withStatus(204)));
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=password"))
                .willReturn(okJson(reponseJetons("""
                        {"azp": "partenaire-backend", "preferred_username": "2250701020304", "iat": 1700000000,
                         "resource_access": {"partenaire-backend": {"roles": ["CHAUFFEUR"]}}}"""))));
        // Par courriel synthétique aussi : c'est le compte obtenu qui compte, pas l'identifiant saisi.
        for (String identifiant : new String[] {"0701020304", "2250701020304@chauffeur.tmk.local"}) {
            assertThatThrownBy(() -> connexion.executer(identifiant, "MotDePasse-1"))
                    .isInstanceOf(AuthentificationRefuseeException.class)
                    .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("CONNEXION_PAR_NUMERO");
        }
        YANGO.verify(2, postRequestedFor(urlPathEqualTo(logout)));

        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=password"))
                .willReturn(okJson(reponseJetons("""
                        {"azp": "partenaire-backend", "preferred_username": "2250701020304", "iat": 1700000000,
                         "resource_access": {"partenaire-backend": {"roles": ["GESTIONNAIRE"]}}}"""))));
        assertThat(connexion.executer("0701020304", "MotDePasse-1").jetonAcces()).isNotBlank();
    }

    @Test
    void rafraichissementRefuseSiLeNumeroAChangeDeTitulaire() {
        long avant = 1_700_000_000L;
        jdbc.sql("INSERT INTO numero_ferme (telephone, ferme_le) VALUES (:t, to_timestamp(:le))")
                .param("t", telephone).param("le", avant + 100).update();
        String charge = "{\"azp\": \"partenaire-admin\", \"preferred_username\": \"" + telephone.substring(1)
                + "\", \"iat\": %d}";
        YANGO.stubFor(post(urlPathEqualTo("/realms/vtc-manager/protocol/openid-connect/logout"))
                .willReturn(aResponse().withStatus(204)));
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=refresh_token"))
                .willReturn(okJson(reponseJetons(charge.formatted(avant + 200)))));

        assertThatThrownBy(() -> rafraichissement.executer(jwt(charge.formatted(avant))))
                .isInstanceOf(AuthentificationRefuseeException.class)
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("NUMERO_CHANGE");
        assertThat(rafraichissement.executer(jwt(charge.formatted(avant + 150))).jetonAcces()).isNotBlank();
    }

    @Test
    void rafraichissementRefuseSiUnAutreTelephoneAPrisLeCompte() {
        long bascule = 1_700_000_000L;
        jdbc.sql("INSERT INTO telephone_remplace (telephone, jetons_depuis) VALUES (:t, to_timestamp(:le))")
                .param("t", telephone).param("le", bascule).update();
        String charge = "{\"azp\": \"partenaire-admin\", \"preferred_username\": \"" + telephone.substring(1)
                + "\", \"iat\": %d}";
        YANGO.stubFor(post(urlPathEqualTo("/realms/vtc-manager/protocol/openid-connect/logout"))
                .willReturn(aResponse().withStatus(204)));
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=refresh_token"))
                .willReturn(okJson(reponseJetons(charge.formatted(bascule + 200)))));

        assertThatThrownBy(() -> rafraichissement.executer(jwt(charge.formatted(bascule - 1))))
                .isInstanceOf(AuthentificationRefuseeException.class)
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("TELEPHONE_REMPLACE");
        // Premier jeton du nouveau téléphone, daté de la bascule même : valable.
        assertThat(rafraichissement.executer(jwt(charge.formatted(bascule))).jetonAcces()).isNotBlank();
    }

    @Test
    void identifiantsRefusesEtKeycloakInjoignable() {
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=password"))
                .willReturn(aResponse().withStatus(401).withHeader("Content-Type", "application/json")
                        .withBody("{\"error\": \"invalid_grant\", \"error_description\": \"Invalid user credentials\"}")));
        assertThatThrownBy(() -> connexion.executer("gestionnaire.a", "mauvais"))
                .isInstanceOf(AuthentificationRefuseeException.class)
                .extracting(e -> ((ExceptionMetier) e).code()).isEqualTo("IDENTIFIANTS_INVALIDES");

        YANGO.stubFor(post(urlPathEqualTo(JETONS)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
        assertThatThrownBy(() -> connexion.executer("gestionnaire.a", "MotDePasse-1"))
                .isInstanceOf(ServiceAuthentificationIndisponibleException.class);
    }

    @Test
    void rafraichissementEtDeconnexionAvecLeClientQuiAObtenuLeJeton() throws Exception {
        String jetonEchange = mapper.readTree(jetons("partenaire-admin")).get("refresh_token").asText();
        String jetonMotDePasse = mapper.readTree(jetons("partenaire-backend")).get("refresh_token").asText();
        YANGO.stubFor(post(urlPathEqualTo(JETONS)).withRequestBody(containing("grant_type=refresh_token"))
                .willReturn(okJson(jetons("partenaire-admin"))));
        YANGO.stubFor(post(urlPathEqualTo("/realms/vtc-manager/protocol/openid-connect/logout"))
                .willReturn(aResponse().withStatus(204)));

        rafraichissement.executer(jetonEchange);
        rafraichissement.executer(jetonMotDePasse);
        deconnexion.executer(jetonEchange, null);

        var demandes = YANGO.findAll(postRequestedFor(urlPathEqualTo(JETONS))
                .withRequestBody(containing("grant_type=refresh_token")));
        assertThat(demandes.get(0).getBodyAsString()).contains("client_id=partenaire-admin");
        assertThat(demandes.get(1).getBodyAsString()).contains("client_id=partenaire-backend");
        YANGO.verify(postRequestedFor(urlPathEqualTo("/realms/vtc-manager/protocol/openid-connect/logout"))
                .withRequestBody(containing("client_id=partenaire-admin")));
        assertThatThrownBy(() -> rafraichissement.executer(" "))
                .isInstanceOf(AuthentificationRefuseeException.class);
    }

    @Test
    void choixDuMotDePasseSelonLaPolitiqueDuRealm() {
        assertThatThrownBy(() -> motDePasse.executer(KEYCLOAK_ID, "court"))
                .isInstanceOf(ExceptionMetier.class).hasMessageContaining("10 caractères");
        YANGO.stubFor(put(urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID + "/reset-password"))
                .willReturn(aResponse().withStatus(400).withHeader("Content-Type", "application/json")
                        .withBody("{\"error\": \"invalidPasswordNotUsernameMessage\"}")));
        assertThatThrownBy(() -> motDePasse.executer(KEYCLOAK_ID, telephone + "0"))
                .isInstanceOf(ExceptionMetier.class).extracting(e -> ((ExceptionMetier) e).code())
                .isEqualTo("MOT_DE_PASSE_REFUSE");

        YANGO.stubFor(put(urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID + "/reset-password"))
                .willReturn(aResponse().withStatus(204)));
        motDePasse.executer(KEYCLOAK_ID, "Un-Mot-De-Passe-Solide");
        assertThat(YANGO.findAll(com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor(
                urlPathEqualTo(ADMIN + "/users/" + KEYCLOAK_ID + "/reset-password")))).hasSize(2);
    }
}
