package ci.tmk.partenaire.infrastructure.stockage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import ci.tmk.partenaire.application.ports.securite.ChiffrementPort;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class StockageMinioChiffreIT {

    /**
     * Serveur compatible S3 (Adobe S3Mock) : les images MinIO ne sont plus publiées librement (ADR 0005). Le client
     * et l'adaptateur sont ceux de la production.
     */
    @Container
    static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:3.11.0")
            .withExposedPorts(9090).waitingFor(Wait.forHttp("/").forPort(9090));

    /** Chiffrement de test réversible et visible : préfixe + inversion des octets. */
    private static final ChiffrementPort CHIFFREMENT = new ChiffrementPort() {
        @Override
        public String chiffrer(String valeur) {
            return valeur;
        }

        @Override
        public String dechiffrer(String valeurChiffree) {
            return valeurChiffree;
        }

        @Override
        public byte[] chiffrer(byte[] contenu) {
            byte[] sortie = new byte[contenu.length + 1];
            sortie[0] = 42;
            for (int i = 0; i < contenu.length; i++) {
                sortie[i + 1] = (byte) ~contenu[i];
            }
            return sortie;
        }

        @Override
        public byte[] dechiffrer(byte[] contenuChiffre) {
            byte[] sortie = new byte[contenuChiffre.length - 1];
            for (int i = 0; i < sortie.length; i++) {
                sortie[i] = (byte) ~contenuChiffre[i + 1];
            }
            return sortie;
        }

        @Override
        public String empreinte(String valeurNormalisee) {
            return valeurNormalisee;
        }
    };

    @Test
    void documentChiffreDansSonCompartimentCreeAuPremierEnvoi() throws Exception {
        MinioClient client = MinioClient.builder()
                .endpoint("http://" + S3.getHost() + ":" + S3.getMappedPort(9090))
                .credentials("cle-test", "secret-test").build();
        StockageMinioChiffre stockage = new StockageMinioChiffre(client, "partenaire-documents", CHIFFREMENT);
        byte[] photo = "photo du permis".getBytes(StandardCharsets.UTF_8);

        stockage.enregistrer("inscriptions/i1/PERMIS.jpg", photo);

        assertThat(stockage.lire("inscriptions/i1/PERMIS.jpg")).isEqualTo(photo);
        try (var brut = client.getObject(GetObjectArgs.builder().bucket("partenaire-documents")
                .object("inscriptions/i1/PERMIS.jpg").build())) {
            assertThat(brut.readAllBytes()).isNotEqualTo(photo).startsWith((byte) 42);
        }
        assertThatThrownBy(() -> stockage.lire("../vtc-documents/x")).isInstanceOf(IllegalArgumentException.class);
    }
}
