package ci.tmk.partenaire.application.domain.credit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class RegleCreditTest {

    @Test
    void creditDisponible() {
        assertThat(RegleCredit.creditDisponible(10_000, 0, 0)).isEqualTo(10_000);
        assertThat(RegleCredit.creditDisponible(10_000, 4_000, 6_000)).isZero();
        assertThat(RegleCredit.creditDisponible(10_000, 12_000, 0)).isZero();
    }

    @Test
    void echeancierUniqueSurLeDelai() {
        Instant debut = Instant.parse("2026-11-09T10:00:00Z");
        var lignes = RegleCredit.echeancier(5_000, 1, debut, Duration.ofHours(48));
        assertThat(lignes).containsExactly(new RegleCredit.LigneEcheancier(1, 5_000, debut.plus(Duration.ofHours(48))));
    }

    @Test
    void echeancierEnDeuxFoisDontLeDernierAbsorbeLeReste() {
        Instant debut = Instant.parse("2026-11-09T10:00:00Z");
        var lignes = RegleCredit.echeancier(35_001, 2, debut, Duration.ofDays(5));
        assertThat(lignes).extracting(RegleCredit.LigneEcheancier::montant).containsExactly(17_500L, 17_501L);
        assertThat(lignes.get(0).date()).isEqualTo(debut.plus(Duration.ofHours(60)));
        assertThat(lignes.get(1).date()).isEqualTo(debut.plus(Duration.ofDays(5)));
    }

    @Test
    void imputationFifoSoldeLaPlusAncienneDAbord() {
        // Scénario 6 : 5 000 sur deux échéances de 3 000 et 4 000.
        UUID premiere = UUID.randomUUID();
        UUID seconde = UUID.randomUUID();
        var affectations = RegleCredit.imputerFifo(5_000, List.of(
                new RegleCredit.EcheanceOuverte(premiere, 3_000), new RegleCredit.EcheanceOuverte(seconde, 4_000)));
        assertThat(affectations).containsExactly(new RegleCredit.Affectation(premiere, 3_000),
                new RegleCredit.Affectation(seconde, 2_000));
    }

    @Test
    void imputationIgnoreLesEcheancesDejaSoldees() {
        UUID soldee = UUID.randomUUID();
        UUID ouverte = UUID.randomUUID();
        assertThat(RegleCredit.imputerFifo(1_000, List.of(new RegleCredit.EcheanceOuverte(soldee, 0),
                new RegleCredit.EcheanceOuverte(ouverte, 4_000))))
                .containsExactly(new RegleCredit.Affectation(ouverte, 1_000));
    }

    @Test
    void montantDeRetenue() {
        // Scénario 5 : dû 5 000, solde 3 000, plancher 1 000 → 2 000.
        assertThat(RegleCredit.montantRetenue(5_000, 3_000, 0, 1_000, 500)).isEqualTo(2_000);
        assertThat(RegleCredit.montantRetenue(1_500, 10_000, 0, 1_000, 500)).isEqualTo(1_500);
        assertThat(RegleCredit.montantRetenue(5_000, 3_000, 1_700, 1_000, 500)).isZero();
        assertThat(RegleCredit.montantRetenue(5_000, 500, 0, 1_000, 500)).isZero();
    }
}
