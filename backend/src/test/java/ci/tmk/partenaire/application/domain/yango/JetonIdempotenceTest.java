package ci.tmk.partenaire.application.domain.yango;

import static org.assertj.core.api.Assertions.assertThat;

import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;
import org.junit.jupiter.api.Test;

class JetonIdempotenceTest {

    private static final String AVANCE = "3f2b8c1e-5d4a-4c3b-9a8e-7f6d5c4b3a21";

    @Test
    void derivePrefixeEtUuidSansTirets() {
        assertThat(JetonIdempotence.pour(TypeOperationYango.TOPUP, AVANCE, 0))
                .isEqualTo("avance-3f2b8c1e5d4a4c3b9a8e7f6d5c4b3a21");
    }

    @Test
    void estDeterministe() {
        assertThat(JetonIdempotence.pour(TypeOperationYango.RETENUE, AVANCE, 0))
                .isEqualTo(JetonIdempotence.pour(TypeOperationYango.RETENUE, AVANCE, 0));
    }

    @Test
    void uneRelanceChangeLeJeton() {
        assertThat(JetonIdempotence.pour(TypeOperationYango.TOPUP, AVANCE, 1))
                .isEqualTo("avance-3f2b8c1e5d4a4c3b9a8e7f6d5c4b3a21-r1");
    }

    @Test
    void referenceCourteOuExotiqueEstHacheeDansLesBornes() {
        String court = JetonIdempotence.pour(TypeOperationYango.BONUS, "42", 0);
        String exotique = JetonIdempotence.pour(TypeOperationYango.BONUS, "réf/2026 11 é".repeat(10), 0);
        assertThat(court).hasSizeBetween(16, 64).matches("[\\x21-\\x7E]+");
        assertThat(exotique).hasSizeBetween(16, 64).matches("[\\x21-\\x7E]+");
    }
}
