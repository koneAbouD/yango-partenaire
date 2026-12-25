package ci.tmk.partenaire.interfaces.rest.chauffeur;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import ci.tmk.partenaire.application.domain.auth.JetonSuivi;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.services.AccesNumeroService;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import ci.tmk.partenaire.application.usecases.auth.RouvrirSessionAppareilUseCase;
import ci.tmk.partenaire.support.Donnees;
import ci.tmk.partenaire.support.TestIntegration;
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

/** Changement de numéro (ADR 0037) : demande du chauffeur, vérification par la gestion, Yango puis la base. */
@AutoConfigureMockMvc
class ChangementNumeroApiIT extends TestIntegration {

    private static final String PROFIL = "/v2/parks/contractors/driver-profile";
    private static final String MOI = "/api/v1/chauffeurs/moi/changement-numero";
    private static final String APPAREIL = "tel-du-chauffeur";
    private static final String JETON = "jeton-appareil-de-test";

    @Autowired
    MockMvc mvc;

    @Autowired
    PolitiqueCreditService politique;

    @Autowired
    RouvrirSessionAppareilUseCase reouverture;

    @Autowired
    AccesNumeroService acces;

    private UUID chauffeur;
    private String ancien;
    private String nouveau;

    @BeforeEach
    void preparer() {
        chauffeur = Donnees.chauffeur(jdbc, "BRONZE");
        ancien = Donnees.telephone(jdbc, chauffeur);
        nouveau = numero();
        session(ancien, APPAREIL, JETON);
        YANGO.stubFor(get(urlPathEqualTo(PROFIL)).willReturn(okJson("""
                {"account": {"work_rule_id": "regle"}, "person": {"full_name": {"first_name": "Awa", "last_name": "Koné"},
                 "contact_info": {"phone": "%s"}}}""".formatted(ancien))));
        YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(okJson("{}")));
    }

    private static String numero() {
        return "+22505" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
    }

    private void session(String telephone, String appareil, String jeton) {
        autoriser(telephone, appareil);
        jdbc.sql("""
                        INSERT INTO session_appareil (id, telephone, appareil_id, empreinte_courante, cree_le, utilisee_le,
                            expire_le) VALUES (:id, :t, :a, :e, now(), now(), now() + interval '1 day')
                        """)
                .param("id", UUID.randomUUID()).param("t", telephone).param("a", appareil)
                .param("e", JetonSuivi.empreinte(jeton)).update();
    }

    private void autoriser(String telephone, String appareil) {
        jdbc.sql("INSERT INTO appareil_connu (telephone, appareil_id, valide_le, valide_par) VALUES (:t, :a, now(), 'test')")
                .param("t", telephone).param("a", appareil).update();
    }

    private int appareils(String telephone) {
        return jdbc.sql("SELECT count(*) FROM appareil_connu WHERE telephone = :t").param("t", telephone)
                .query(Integer.class).single();
    }

    /** Jeton tout neuf : postérieur à un changement que le test vient de faire. */
    private static JwtRequestPostProcessor chauffeur(String telephone) {
        return chauffeur(telephone, Instant.now().plusSeconds(5), "partenaire-admin");
    }

    private static JwtRequestPostProcessor chauffeur(String telephone, Instant emisLe, String client) {
        return jwt().jwt(j -> j.claim("telephone", telephone).claim("preferred_username", telephone.substring(1))
                        .claim("azp", client).issuedAt(emisLe).expiresAt(emisLe.plusSeconds(300)))
                .authorities(new SimpleGrantedAuthority("ROLE_CHAUFFEUR"));
    }

    private static JwtRequestPostProcessor role(String role) {
        return role(role, "u.gestion");
    }

    private static JwtRequestPostProcessor role(String role, String utilisateur) {
        return jwt().jwt(j -> j.claim("preferred_username", utilisateur))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private ResultActions demander(String numero, String jeton, String appareil) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(MOI).with(chauffeur(ancien))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"nouveauTelephone": "%s", "jetonAppareil": "%s", "appareilId": "%s"}
                        """.formatted(numero, jeton, appareil)));
    }

    private UUID demande() {
        return jdbc.sql("SELECT id FROM changement_numero WHERE chauffeur_id = :c ORDER BY cree_le DESC LIMIT 1")
                .param("c", chauffeur).query(UUID.class).single();
    }

    private String statut() {
        return jdbc.sql("SELECT statut FROM changement_numero WHERE id = :id").param("id", demande())
                .query(String.class).single();
    }

    private ResultActions accepter(String corps) throws Exception {
        return accepter(corps, role("ADMIN"));
    }

    private ResultActions accepter(String corps, JwtRequestPostProcessor qui) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/changements-numero/{id}/acceptation", demande())
                .with(qui).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private static String confirme(String numero) {
        return "{\"ancienNumero\": \"CONFIRME\", \"numeroDicte\": \"" + numero + "\"}";
    }

    private static void code(ResultActions r, String code) throws Exception {
        r.andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void demandeVerifieePuisNumeroChangeChezYangoEtIci() throws Exception {
        autoriser(ancien, "vieux-telephone");
        autoriser(nouveau, "telephone-d-un-inconnu");

        demander(nouveau.substring(4), JETON, APPAREIL).andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(content().string(not(containsString(nouveau.substring(4, 10)))));
        // Rien ne change avant l'accord de la gestion.
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo(ancien);

        // La gestion voit l'ancien numéro, pour appeler ; du nouveau, pas même les derniers chiffres.
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/changements-numero").with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ancienTelephone").value(ancien))
                .andExpect(jsonPath("$[0].dernierChangement").isEmpty())
                .andExpect(content().string(not(containsString(nouveau.substring(10)))));

        accepter(confirme(nouveau.substring(4))).andExpect(status().isNoContent());

        YANGO.verify(putRequestedFor(urlPathEqualTo(PROFIL))
                .withRequestBody(matchingJsonPath("$.person.contact_info.phone", equalTo(nouveau)))
                .withRequestBody(matchingJsonPath("$.account.work_rule_id", equalTo("regle"))));
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo(nouveau);
        assertThat(statut()).isEqualTo("ACCEPTEE");

        // L'ancien numéro n'ouvre plus rien ; sous le nouveau, seul le téléphone du chauffeur est autorisé.
        assertThat(appareils(ancien)).isZero();
        assertThat(jdbc.sql("SELECT appareil_id FROM appareil_connu WHERE telephone = :t").param("t", nouveau)
                .query(String.class).list()).containsExactly(APPAREIL);
        assertThatThrownBy(() -> reouverture.executer(JETON, APPAREIL))
                .isInstanceOf(AuthentificationRefuseeException.class)
                .extracting(e -> ((AuthentificationRefuseeException) e).code()).isEqualTo("NUMERO_CHANGE");
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/moi/situation")
                        .with(chauffeur(ancien, Instant.now().minusSeconds(60), "partenaire-admin")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("NUMERO_CHANGE"));

        // Les recharges restent possibles aussitôt.
        assertThat(politique.motifsBlocage(politique.chauffeur(chauffeur))).isEmpty();

        // Numéros jamais en clair dans l'audit.
        assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE apres::text LIKE :n OR apres::text LIKE :a")
                .param("n", "%" + nouveau + "%").param("a", "%" + ancien + "%").query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT gabarit FROM notification WHERE canal = 'PUSH'").query(String.class).list())
                .contains("NUMERO_DEMANDE", "NUMERO_CHANGE");
        assertThat(jdbc.sql("SELECT count(*) FROM notification WHERE canal IN ('SMS', 'WHATSAPP')")
                .query(Integer.class).single()).isZero();

        // Un nouveau changement reste possible aussitôt : l'administrateur voit la date du précédent et juge.
        ancien = nouveau;
        session(ancien, "autre", "jeton-2");
        demander(numero(), "jeton-2", "autre").andExpect(status().isCreated());
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/changements-numero").with(role("ADMIN")))
                .andExpect(jsonPath("$[0].dernierChangement").isNotEmpty());
    }

    private ResultActions creerParGestion(String numero) throws Exception {
        return creerParGestion(numero, role("GESTIONNAIRE", "u.createur"));
    }

    private ResultActions creerParGestion(String numero, JwtRequestPostProcessor qui) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/chauffeurs/{id}/changement-numero", chauffeur)
                .with(qui).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nouveauTelephone\": \"" + numero + "\"}"));
    }

    @Test
    void sansLeCodeDAccesOuAvecUnNumeroPrisLaDemandeEstRefusee() throws Exception {
        code(demander(nouveau, "jeton-invente", APPAREIL), "SESSION_A_ROUVRIR");
        code(demander(nouveau, JETON, "autre-appareil"), "SESSION_A_ROUVRIR");
        code(demander(ancien, JETON, APPAREIL), "NUMERO_IDENTIQUE");
        UUID autre = Donnees.chauffeur(jdbc, "BRONZE");
        code(demander(Donnees.telephone(jdbc, autre), JETON, APPAREIL), "NUMERO_DEJA_UTILISE");
        String prospecteur = numero();
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone) VALUES (:id, 'Inza', :t)")
                .param("id", UUID.randomUUID()).param("t", prospecteur).update();
        code(demander(prospecteur, JETON, APPAREIL), "NUMERO_DEJA_UTILISE");

        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        code(demander(numero(), JETON, APPAREIL), "DEMANDE_EN_COURS");
    }

    @Test
    void leChauffeurAnnuleEtUneDemandeSansReponseExpire() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get(MOI).with(chauffeur(ancien))).andExpect(status().isNoContent());
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        mvc.perform(MockMvcRequestBuilders.delete(MOI).with(chauffeur(ancien))).andExpect(status().isNoContent());
        code(accepter(confirme(nouveau)), "DEMANDE_CLOSE");

        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        jdbc.sql("UPDATE changement_numero SET expire_le = now() - interval '1 minute' WHERE statut = 'EN_ATTENTE'")
                .update();
        mvc.perform(MockMvcRequestBuilders.get(MOI).with(chauffeur(ancien)))
                .andExpect(jsonPath("$.statut").value("EXPIREE"));
        code(accepter(confirme(nouveau)), "DEMANDE_CLOSE");
        // La demande expirée ne bloque pas la suivante.
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
    }

    @Test
    void numeroDicteDifferentRefuseApresCinqEssais() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        for (int i = 0; i < 4; i++) {
            code(accepter(confirme("0102030405")), "NUMERO_NON_CONFORME");
        }
        code(accepter(confirme("0102030405")), "DEMANDE_REFUSEE");
        assertThat(statut()).isEqualTo("REFUSEE");
        code(accepter(confirme(nouveau)), "DEMANDE_CLOSE");
        assertThat(YANGO.findAll(putRequestedFor(urlPathEqualTo(PROFIL)))).isEmpty();
    }

    @Test
    void leRefusPrevientLeChauffeurAvecSonMotif() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/changements-numero/{id}/refus", demande())
                        .with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motif\": \"Identité non confirmée\"}"))
                .andExpect(status().isNoContent());

        assertThat(jdbc.sql("SELECT contenu FROM notification WHERE gabarit = 'NUMERO_REFUSE' AND canal = 'PUSH'")
                .query(String.class).list()).singleElement().asString().contains("Identité non confirmée");
        // Lu par l'application, qui annonce le refus.
        mvc.perform(MockMvcRequestBuilders.get(MOI).with(chauffeur(ancien)))
                .andExpect(jsonPath("$.statut").value("REFUSEE"))
                .andExpect(jsonPath("$.motif").value("Identité non confirmée"));
    }

    @Test
    void ancienNumeroInjoignableExigeLIdentiteEtUnMotif() throws Exception {
        creerParGestion(nouveau).andExpect(status().isNoContent());
        String injoignable = "{\"ancienNumero\": \"INJOIGNABLE\", \"identiteVerifiee\": %s, \"motif\": \"%s\", "
                + "\"numeroDicte\": \"" + nouveau + "\"}";
        code(accepter(injoignable.formatted("false", "SIM perdue")), "IDENTITE_A_VERIFIER");
        code(accepter(injoignable.formatted("true", " ")), "IDENTITE_A_VERIFIER");
        accepter(injoignable.formatted("true", "SIM perdue")).andExpect(status().isNoContent());
        // Créée par la gestion : aucun téléphone n'est autorisé d'office.
        assertThat(appareils(nouveau)).isZero();
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo(nouveau);
    }

    @Test
    void yangoRefuseRienNeChangeEtLaDemandeResteATraiter() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"code\": \"invalid_phone\", \"message\": \"phone is invalid\"}")));
        code(accepter(confirme(nouveau)), "MODIFICATION_REFUSEE");
        assertThat(statut()).isEqualTo("EN_ATTENTE");
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo(ancien);
        assertThat(appareils(ancien)).isEqualTo(1);

        YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(okJson("{}")));
        accepter(confirme(nouveau)).andExpect(status().isNoContent());
    }

    @Test
    void acceptationInterrompueRepriseMemeSiLaSynchronisationEstPassee() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        jdbc.sql("UPDATE changement_numero SET statut = 'EN_COURS', traite_le = now()").update();
        code(accepter(confirme(nouveau)), "DEMANDE_EN_COURS");

        jdbc.sql("UPDATE changement_numero SET traite_le = now() - interval '5 minutes'").update();
        jdbc.sql("UPDATE chauffeur SET telephone = :t WHERE id = :id").param("t", nouveau).param("id", chauffeur).update();
        accepter(confirme(nouveau)).andExpect(status().isNoContent());
        assertThat(statut()).isEqualTo("ACCEPTEE");
        assertThat(appareils(ancien)).isZero();
    }

    @Test
    void chauffeurAussiProspecteurPasseParLaGestionQuiChangeLesDeux() throws Exception {
        UUID prospecteur = UUID.randomUUID();
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone) VALUES (:id, 'Awa Koné', :t)")
                .param("id", prospecteur).param("t", ancien).update();
        code(demander(nouveau, JETON, APPAREIL), "NUMERO_PARTAGE");

        creerParGestion(nouveau).andExpect(status().isNoContent());
        accepter(confirme(nouveau)).andExpect(status().isNoContent());
        assertThat(jdbc.sql("SELECT telephone FROM prospecteur WHERE id = :id").param("id", prospecteur)
                .query(String.class).single()).isEqualTo(nouveau);
    }

    @Test
    void demandeCreeeParUnGestionnaireVerifieeParUnAdministrateur() throws Exception {
        creerParGestion(nouveau).andExpect(status().isNoContent());
        // Seuls les administrateurs sont prévenus : eux seuls peuvent la traiter.
        assertThat(alertes("ADMIN")).contains("NUMERO_A_VALIDER");
        assertThat(alertes("GESTIONNAIRE")).doesNotContain("NUMERO_A_VALIDER");
        accepter(confirme(nouveau)).andExpect(status().isNoContent());
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo(nouveau);
    }

    private String alertes(String role) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/alertes").with(role(role)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void refusMotiveMontreAuChauffeurEtTraitementReserveAuxAdministrateurs() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        for (String role : new String[] {"CHAUFFEUR", "PROSPECTEUR", "SUPERVISEUR", "GESTIONNAIRE"}) {
            mvc.perform(MockMvcRequestBuilders.get("/api/v1/changements-numero").with(role(role)))
                    .andExpect(status().isForbidden());
            mvc.perform(MockMvcRequestBuilders.post("/api/v1/changements-numero/{id}/acceptation", demande())
                            .with(role(role)).contentType(MediaType.APPLICATION_JSON).content(confirme(nouveau)))
                    .andExpect(status().isForbidden());
            mvc.perform(MockMvcRequestBuilders.post("/api/v1/changements-numero/{id}/refus", demande())
                            .with(role(role)).contentType(MediaType.APPLICATION_JSON).content("{\"motif\": \"Non\"}"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/changements-numero/{id}/refus", demande())
                        .with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motif\": \"Le chauffeur n'a rien demandé\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(MockMvcRequestBuilders.get(MOI).with(chauffeur(ancien)))
                .andExpect(jsonPath("$.statut").value("REFUSEE"))
                .andExpect(jsonPath("$.motif").value("Le chauffeur n'a rien demandé"));
    }

    @Test
    void numeroChangeAuControlRoomAucunAccesDAvantNeSurvit() {
        jdbc.sql("UPDATE chauffeur SET telephone = :t WHERE id = :id").param("t", nouveau).param("id", chauffeur).update();
        autoriser(nouveau, "ancien-titulaire");
        acces.changer(ancien, nouveau, "yango");
        assertThat(appareils(ancien)).isZero();
        assertThat(appareils(nouveau)).isZero();

        // Numéro quitté mais encore porté par quelqu'un : ses accès restent.
        autoriser(nouveau, "tel");
        acces.changer(nouveau, null, "yango");
        assertThat(appareils(nouveau)).isEqualTo(1);
    }

    /** Le compte Keycloak ne connaît que le numéro : le jeton de l'ancien titulaire désigne désormais un autre. */
    @Test
    void lAncienTitulaireDUnNumeroReattribueNEntrePasDansLeCompteDuNouveau() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        accepter(confirme(nouveau)).andExpect(status().isNoContent());
        Instant avant = Instant.now().minusSeconds(60);
        // Celui qui avait le nouveau numéro avant ce chauffeur.
        situation(chauffeur(nouveau, avant, "partenaire-admin")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NUMERO_CHANGE"));
        situation(chauffeur(nouveau)).andExpect(status().isOk());

        // L'ancien numéro passe à un autre chauffeur : le premier garde un jeton vivant.
        UUID autre = Donnees.chauffeur(jdbc, "BRONZE");
        jdbc.sql("UPDATE chauffeur SET telephone = :t WHERE id = :id").param("t", ancien).param("id", autre).update();
        situation(chauffeur(ancien, avant, "partenaire-admin")).andExpect(status().isUnauthorized());
        situation(chauffeur(ancien)).andExpect(status().isOk());
    }

    @Test
    void jetonObtenuAutrementQueParLaConnexionParNumeroRefuse() throws Exception {
        for (String client : new String[] {"partenaire-backend", "vtc-mobile"}) {
            situation(chauffeur(ancien, Instant.now(), client)).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("CONNEXION_PAR_NUMERO"));
        }
    }

    private ResultActions situation(JwtRequestPostProcessor qui) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/chauffeurs/moi/situation").with(qui));
    }

    @Test
    void conditionsReverifieesALAcceptation() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        UUID prospecteur = UUID.randomUUID();
        jdbc.sql("INSERT INTO prospecteur (id, nom, telephone) VALUES (:id, 'Inza', :t)")
                .param("id", prospecteur).param("t", nouveau).update();
        code(accepter(confirme(nouveau)), "NUMERO_DEJA_UTILISE");
        jdbc.sql("DELETE FROM prospecteur WHERE id = :id").param("id", prospecteur).update();
        jdbc.sql("UPDATE chauffeur SET work_status_yango = 'fired' WHERE id = :id").param("id", chauffeur).update();
        code(accepter(confirme(nouveau)), "CHAUFFEUR_INACTIF");
        assertThat(statut()).isEqualTo("EN_ATTENTE");
        assertThat(YANGO.findAll(putRequestedFor(urlPathEqualTo(PROFIL)))).isEmpty();
    }

    @Test
    void demandeTraiteeAilleursPendantLAppelAYangoRienNEstEcrit() throws Exception {
        demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
        YANGO.stubFor(put(urlPathEqualTo(PROFIL)).willReturn(okJson("{}").withFixedDelay(1500)));
        CompletableFuture<ResultActions> acceptation = CompletableFuture.supplyAsync(() -> {
            try {
                return accepter(confirme(nouveau));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        for (int i = 0; i < 100 && !"EN_COURS".equals(statut()); i++) {
            Thread.sleep(20);
        }
        jdbc.sql("UPDATE changement_numero SET statut = 'REFUSEE' WHERE statut = 'EN_COURS'").update();
        code(acceptation.get(20, TimeUnit.SECONDS), "DEMANDE_CLOSE");
        assertThat(statut()).isEqualTo("REFUSEE");
        assertThat(Donnees.telephone(jdbc, chauffeur)).isEqualTo(ancien);
        assertThat(appareils(ancien)).isEqualTo(1);
    }

    @Test
    void demandesEtEssaisPlafonnes() throws Exception {
        for (int i = 0; i < 3; i++) {
            demander(nouveau, JETON, APPAREIL).andExpect(status().isCreated());
            mvc.perform(MockMvcRequestBuilders.delete(MOI).with(chauffeur(ancien))).andExpect(status().isNoContent());
        }
        for (int i = 0; i < 7; i++) {
            code(demander(nouveau, JETON, APPAREIL), "TROP_DE_DEMANDES");
        }
        demander(nouveau, JETON, APPAREIL).andExpect(status().isTooManyRequests());
        // La gestion n'est pas concernée.
        creerParGestion(nouveau).andExpect(status().isNoContent());
    }
}
