package ci.tmk.partenaire.yango;

import static ci.tmk.partenaire.support.StubsYango.TRANSACTIONS_V3;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import ci.tmk.partenaire.commun.ExceptionMetier;
import ci.tmk.partenaire.support.TestIntegration;
import ci.tmk.partenaire.yango.internal.TraitementOutboxYango;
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
    OperationYangoService service;

    @Autowired
    TraitementOutboxYango traitement;

    @Autowired
    ApplicationEvents evenements;

    @Test
    void lOperationAttendLaSaisieManuellePuisEstConfirmee() {
        UUID id = service.planifierEcriture(TypeOperationYango.TOPUP, UUID.randomUUID(),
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
        UUID id = service.planifierEcriture(TypeOperationYango.BONUS, UUID.randomUUID(),
                UUID.randomUUID().toString(), EcritureSoldeYango.bonus("drv-1", 2000, "Bonus"), "gestionnaire");
        traitement.envoyerOperationsEnAttente();

        assertThatThrownBy(() -> service.abandonner(id, "", "admin")).isInstanceOf(ExceptionMetier.class);
        assertThat(service.abandonner(id, "Doublon", "admin").statut()).isEqualTo(StatutOperationYango.ECHEC);
        assertThat(evenements.stream(OperationYangoTerminee.class)).singleElement()
                .satisfies(e -> assertThat(e.succes()).isFalse());
    }
}
