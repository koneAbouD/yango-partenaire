package ci.tmk.partenaire.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import ci.tmk.partenaire.infrastructure.config.properties.ProspectionProperties;
import org.junit.jupiter.api.Test;

class ChiffrementAesGcmTest {

    private static ChiffrementAesGcm chiffrement(String cle, String empreinte) {
        return new ChiffrementAesGcm(new ProspectionProperties(cle, empreinte, "", "0", "/tmp", 1000,
                new BigDecimal("0.3"), java.time.Duration.ofMinutes(15), new ProspectionProperties.AntiFraude(5, 3, new BigDecimal("0.0003"))));
    }

    private final ChiffrementAesGcm chiffrement = chiffrement("secret-de-chiffrement-123", "secret-d-empreinte-456");

    @Test
    void allerRetourAvecIvAleatoire() {
        String a = chiffrement.chiffrer("+2250701020304");
        String b = chiffrement.chiffrer("+2250701020304");

        assertThat(a).isNotEqualTo(b).doesNotContain("0701020304");
        assertThat(chiffrement.dechiffrer(a)).isEqualTo("+2250701020304");
        byte[] photo = "contenu-photo".getBytes(StandardCharsets.UTF_8);
        assertThat(chiffrement.dechiffrer(chiffrement.chiffrer(photo))).isEqualTo(photo);
    }

    @Test
    void empreinteStableEtDependanteDeLaCle() {
        assertThat(chiffrement.empreinte("tel:+2250701020304")).isEqualTo(chiffrement.empreinte("tel:+2250701020304"))
                .hasSize(64);
        assertThat(chiffrement("secret-de-chiffrement-123", "autre-secret-d-empreinte").empreinte("tel:+2250701020304"))
                .isNotEqualTo(chiffrement.empreinte("tel:+2250701020304"));
    }

    @Test
    void donneeAltereeOuMauvaiseCleRefusee() {
        byte[] chiffre = chiffrement.chiffrer("secret".getBytes(StandardCharsets.UTF_8));
        chiffre[chiffre.length - 1] ^= 1;
        assertThatThrownBy(() -> chiffrement.dechiffrer(chiffre)).isInstanceOf(IllegalStateException.class);
        String valeur = chiffrement.chiffrer("x");
        assertThatThrownBy(() -> chiffrement("une-autre-cle-secrete", "secret-d-empreinte-456").dechiffrer(valeur))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void secretAbsentOuTropCourtRefuse() {
        assertThatThrownBy(() -> chiffrement("", "secret-d-empreinte-456")).hasMessageContaining("cle-chiffrement");
        assertThatThrownBy(() -> chiffrement("secret-de-chiffrement-123", "court")).hasMessageContaining("cle-empreinte");
    }
}
