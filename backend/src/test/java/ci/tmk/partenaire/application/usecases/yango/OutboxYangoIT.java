package ci.tmk.partenaire.application.usecases.yango;

import static ci.tmk.partenaire.support.StubsYango.TRANSACTIONS_V3;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.support.StubsYango;
import ci.tmk.partenaire.support.TestIntegration;
import ci.tmk.partenaire.application.domain.yango.AlerteYango;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.OperationYango;
import ci.tmk.partenaire.application.domain.yango.OperationYangoTerminee;
import ci.tmk.partenaire.application.domain.yango.StatutOperationYango;
import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import ci.tmk.partenaire.application.services.OperationYangoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class OutboxYangoIT extends TestIntegration {

    @Autowired
    OperationYangoService planification;

    @Autowired
    GererOperationYangoUseCase service;

    @Autowired
    GetEtatIntegrationUseCase etat;

    @Autowired
    TraiterOutboxYangoUseCase traitement;

    @Autowired
    ApplicationEvents evenements;

    private final UUID chauffeur = UUID.randomUUID();

    private UUID planifierRecharge(String ref) {
        return planification.planifierEcriture(TypeOperationYango.TOPUP, chauffeur, ref,
                EcritureSoldeYango.recharge("drv-1", 5000, "Avance"), "gestionnaire.test");
    }

    /** Rend l'opération immédiatement éligible au prochain passage du job. */
    private void echoir(UUID operation) {
        jdbc.sql("UPDATE operation_yango SET prochaine_action_le = now() - interval '1 second' WHERE id = :id")
                .param("id", operation).update();
    }

    @Test
    void planifierEstIdempotent() {
        String ref = UUID.randomUUID().toString();
        UUID premier = planifierRecharge(ref);
        UUID second = planifierRecharge(ref);

        assertThat(second).isEqualTo(premier);
        OperationYango op = service.lire(premier);
        assertThat(op.statut()).isEqualTo(StatutOperationYango.A_ENVOYER);
        assertThat(op.idempotencyToken()).isEqualTo("avance-" + ref.replace("-", ""));
    }

    @Test
    void inProgressPuisSuccesPublieLaFinDOperation() {
        UUID id = planifierRecharge(UUID.randomUUID().toString());
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-10", 1, "in_progress"));

        assertThat(traitement.envoyerOperationsEnAttente()).isEqualTo(1);

        OperationYango enCours = service.lire(id);
        assertThat(enCours.statut()).isEqualTo(StatutOperationYango.EN_COURS);
        assertThat(enCours.yangoId()).isEqualTo("tx-10");
        assertThat(enCours.prochaineActionLe()).isAfter(Instant.now().plus(Duration.ofSeconds(3)));
        assertThat(evenements.stream(OperationYangoTerminee.class)).isEmpty();

        // Encore en cours à la première vérification : backoff au palier suivant (15 s).
        StubsYango.statutReponse(YANGO, "tx-10", StubsYango.statut("tx-10", 1, "in_progress", "5000.0000"));
        echoir(id);
        assertThat(traitement.verifierOperationsEnCours()).isEqualTo(1);
        OperationYango toujours = service.lire(id);
        assertThat(toujours.verifications()).isEqualTo(1);
        assertThat(toujours.prochaineActionLe()).isAfter(Instant.now().plus(Duration.ofSeconds(10)));

        StubsYango.statutReponse(YANGO, "tx-10", StubsYango.statut("tx-10", 1, "success", "5000.0000"));
        echoir(id);
        traitement.verifierOperationsEnCours();

        assertThat(service.lire(id).statut()).isEqualTo(StatutOperationYango.SUCCES);
        assertThat(evenements.stream(OperationYangoTerminee.class)).singleElement().satisfies(e -> {
            assertThat(e.succes()).isTrue();
            assertThat(e.montant()).isEqualTo(5000);
            assertThat(e.chauffeurId()).isEqualTo(chauffeur);
            assertThat(e.reference()).isEqualTo("tx-10");
        });
        assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'YANGO_ECRITURE'").query(Long.class).single())
                .isEqualTo(1);
    }

    @Test
    void echecYangoNePublieQuUnEchecEtUneAlerte() {
        // Scénario 3 : aucune dette ne doit être créée sur un fail.
        UUID id = planifierRecharge(UUID.randomUUID().toString());
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-11", 1, "in_progress"));
        traitement.envoyerOperationsEnAttente();
        StubsYango.statutReponse(YANGO, "tx-11", StubsYango.statut("tx-11", 1, "fail", "5000.0000"));
        echoir(id);

        traitement.verifierOperationsEnCours();

        assertThat(service.lire(id).statut()).isEqualTo(StatutOperationYango.ECHEC);
        assertThat(evenements.stream(OperationYangoTerminee.class)).singleElement()
                .satisfies(e -> assertThat(e.succes()).isFalse());
        assertThat(evenements.stream(AlerteYango.class)).singleElement()
                .satisfies(a -> assertThat(a.code()).isEqualTo("ECHEC_TOPUP"));
    }

    @Test
    void coupureReseauPuisRenvoiAvecLeMemeJeton() {
        // Scénario 4 : une seule recharge chez Yango malgré la coupure.
        String ref = UUID.randomUUID().toString();
        UUID id = planifierRecharge(ref);
        StubsYango.transactionApresCoupure(YANGO, StubsYango.transaction("tx-12", 1, "success"));

        traitement.envoyerOperationsEnAttente();

        String jeton = "avance-" + ref.replace("-", "");
        assertThat(service.lire(id).statut()).isEqualTo(StatutOperationYango.SUCCES);
        YANGO.verify(2, postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3))
                .withHeader("X-Idempotency-Token", equalTo(jeton)));
    }

    @Test
    void pannePersistanteReporteLEnvoiPuisAlerte() {
        UUID id = planifierRecharge(UUID.randomUUID().toString());
        StubsYango.transactionErreur(YANGO, 503, "unavailable", "Maintenance");

        traitement.envoyerOperationsEnAttente();
        OperationYango reportee = service.lire(id);
        assertThat(reportee.statut()).isEqualTo(StatutOperationYango.A_ENVOYER);
        assertThat(reportee.tentatives()).isEqualTo(1);
        assertThat(reportee.prochaineActionLe()).isAfter(Instant.now().plus(Duration.ofSeconds(5)));
        assertThat(traitement.envoyerOperationsEnAttente()).isZero();

        echoir(id);
        traitement.envoyerOperationsEnAttente();
        assertThat(service.lire(id).alerteEmise()).isTrue();
        assertThat(evenements.stream(AlerteYango.class)).singleElement()
                .satisfies(a -> assertThat(a.code()).isEqualTo("ENVOI_IMPOSSIBLE"));
        assertThat(evenements.stream(OperationYangoTerminee.class)).isEmpty();
    }

    @Test
    void droitsInsuffisantsMettentEnEchecPuisRelanceAvecNouveauJeton() {
        String ref = UUID.randomUUID().toString();
        UUID id = planifierRecharge(ref);
        StubsYango.transactionErreur(YANGO, 403, "forbidden", "No access");

        traitement.envoyerOperationsEnAttente();

        OperationYango echec = service.lire(id);
        assertThat(echec.statut()).isEqualTo(StatutOperationYango.ECHEC);
        assertThat(echec.derniereErreur()).contains("Droits insuffisants");
        assertThat(etat.operationsAQuestionner(10)).extracting(OperationYango::id).contains(id);

        OperationYango relancee = service.relancer(id, "admin.test");
        assertThat(relancee.statut()).isEqualTo(StatutOperationYango.A_ENVOYER);
        assertThat(relancee.idempotencyToken()).isEqualTo("avance-" + ref.replace("-", "") + "-r1");
        assertThatThrownBy(() -> service.relancer(id, "admin.test")).isInstanceOf(ExceptionMetier.class);
    }

    @Test
    void conflit409MetEnEchec() {
        UUID id = planifierRecharge(UUID.randomUUID().toString());
        StubsYango.transactionErreur(YANGO, 409, "conflict", "Token already used");

        traitement.envoyerOperationsEnAttente();

        assertThat(service.lire(id).statut()).isEqualTo(StatutOperationYango.ECHEC);
        assertThat(service.lire(id).derniereErreur()).contains("409");
    }

    @Test
    void statutIllisibleNeConclutJamaisAUnEchec() {
        UUID id = planifierRecharge(UUID.randomUUID().toString());
        StubsYango.transactionReponse(YANGO, StubsYango.transaction("tx-13", 1, "in_progress"));
        traitement.envoyerOperationsEnAttente();
        YANGO.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlPathEqualTo(StubsYango.STATUT_V3))
                .willReturn(com.github.tomakehurst.wiremock.client.WireMock.aResponse().withStatus(500)));

        for (int i = 0; i < 4; i++) {
            echoir(id);
            traitement.verifierOperationsEnCours();
        }

        OperationYango op = service.lire(id);
        assertThat(op.statut()).isEqualTo(StatutOperationYango.EN_COURS);
        assertThat(op.alerteEmise()).isTrue();
        assertThat(evenements.stream(AlerteYango.class)).singleElement()
                .satisfies(a -> assertThat(a.code()).isEqualTo("STATUT_INCONNU"));
    }
}
