package ci.tmk.partenaire.application.domain.credit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ci.tmk.partenaire.application.exception.TransitionInterditeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class StatutAvanceTest {

    @ParameterizedTest
    @CsvSource({
            "DEMANDEE, VALIDEE", "DEMANDEE, REFUSEE", "VALIDEE, RECHARGE_EN_COURS",
            "RECHARGE_EN_COURS, EN_COURS", "RECHARGE_EN_COURS, ECHEC_RECHARGE",
            "EN_COURS, PARTIELLEMENT_REMBOURSEE", "EN_COURS, SOLDEE", "PARTIELLEMENT_REMBOURSEE, SOLDEE",
            "EN_COURS, EN_RETARD", "EN_RETARD, CONTENTIEUX", "EN_RETARD, PARTIELLEMENT_REMBOURSEE",
            "CONTENTIEUX, SOLDEE", "CONTENTIEUX, ANNULEE", "EN_COURS, ANNULEE"})
    void transitionsAutorisees(StatutAvance depuis, StatutAvance vers) {
        assertThat(depuis.verifierTransition(vers)).isEqualTo(vers);
    }

    @ParameterizedTest
    @CsvSource({
            "DEMANDEE, EN_COURS", "DEMANDEE, RECHARGE_EN_COURS", "RECHARGE_EN_COURS, SOLDEE",
            "ECHEC_RECHARGE, EN_COURS", "CONTENTIEUX, EN_COURS", "REFUSEE, VALIDEE", "VALIDEE, EN_COURS",
            "EN_COURS, REFUSEE"})
    void transitionsInterdites(StatutAvance depuis, StatutAvance vers) {
        assertThatThrownBy(() -> depuis.verifierTransition(vers))
                .isInstanceOf(TransitionInterditeException.class)
                .hasMessageContaining(depuis + " → " + vers);
    }

    @ParameterizedTest
    @EnumSource(value = StatutAvance.class, names = {"SOLDEE", "REFUSEE", "ECHEC_RECHARGE", "ANNULEE"})
    void etatsTerminaux(StatutAvance terminal) {
        for (StatutAvance cible : StatutAvance.values()) {
            assertThat(terminal.peutPasserA(cible)).isFalse();
        }
    }
}
