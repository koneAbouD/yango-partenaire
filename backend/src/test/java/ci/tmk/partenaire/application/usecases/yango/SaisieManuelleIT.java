package ci.tmk.partenaire.application.usecases.yango;

import static ci.tmk.partenaire.support.StubsYango.TRANSACTIONS_V3;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import ci.tmk.partenaire.application.exception.ExceptionMetier;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

/** Repli section 3.3 : sans droit d'écriture, le gestionnaire saisit l'opération dans le Control room. */
@RecordApplicationEvents
@TestPropertySource(properties = "yango.mode=MANUEL")
class SaisieManuelleIT extends TestIntegration {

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

    @Test
    void lOperationAttendLaSaisieManuellePuisEstConfirmee() {
        UUID id = planification.planifierEcriture(TypeOperationYango.TOPUP, UUID.randomUUID(),
                UUID.randomUUID().toString(), EcritureSoldeYango.recharge("drv-1", 5000, "Avance"), "gestionnaire");

        traitement.envoyerOperationsEnAttente();

        assertThat(service.lire(id).statut()).isEqualTo(StatutOperationYango.SAISIE_MANUELLE);
        YANGO.verify(0, postRequestedFor(urlPathEqualTo(TRANSACTIONS_V3)));
        assertThat(evenements.stream(AlerteYango.class)).singleElement()
                .satisfies(a -> assertThat(a.code()).isEqualTo("SAISIE_MANUELLE"));

        assertThatThrownBy(() -> service.confirmerSaisieManuelle(id, " ", "gestionnaire"))
                .isInstanceOf(ExceptionMetier.class);
        OperationYango confirmee = service.confirmerSaisieManuelle(id, "CR-2026-0042", "gestionnaire");

        assertThat(confirmee.statut()).isEqualTo(StatutOperationYango.SUCCES);
        assertThat(confirmee.referenceManuelle()).isEqualTo("CR-2026-0042");
        assertThat(evenements.stream(OperationYangoTerminee.class)).singleElement()
                .satisfies(e -> assertThat(e.reference()).isEqualTo("CR-2026-0042"));
    }

    @Test
    void abandonExigeUnMotif() {
        UUID id = planification.planifierEcriture(TypeOperationYango.BONUS, UUID.randomUUID(),
                UUID.randomUUID().toString(), EcritureSoldeYango.bonus("drv-1", 2000, "Bonus"), "gestionnaire");
        traitement.envoyerOperationsEnAttente();

        assertThatThrownBy(() -> service.abandonner(id, "", "admin")).isInstanceOf(ExceptionMetier.class);
        assertThat(service.abandonner(id, "Doublon", "admin").statut()).isEqualTo(StatutOperationYango.ECHEC);
        assertThat(evenements.stream(OperationYangoTerminee.class)).singleElement()
                .satisfies(e -> assertThat(e.succes()).isFalse());
    }
}
