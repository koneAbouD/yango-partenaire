package ci.tmk.partenaire.infrastructure.stockage;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import ci.tmk.partenaire.application.ports.securite.ChiffrementPort;
import ci.tmk.partenaire.application.ports.stockage.StockageDocuments;
import ci.tmk.partenaire.infrastructure.config.properties.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Documents dans le MinIO partagé avec VTC Manager (compartiment propre à Partenaire), chiffrés (AES-GCM) avant
 * l'envoi : MinIO ne voit jamais une photo en clair. Le compartiment est créé au premier envoi s'il manque.
 */
@Component
@ConditionalOnProperty(name = "prospection.stockage", havingValue = "minio")
class StockageMinioChiffre implements StockageDocuments {

    private final MinioClient minio;
    private final String compartiment;
    private final ChiffrementPort chiffrement;
    private volatile boolean compartimentPret;

    @Autowired
    StockageMinioChiffre(MinioProperties proprietes, ChiffrementPort chiffrement) {
        this(MinioClient.builder().endpoint(proprietes.endpoint())
                .credentials(proprietes.accessKey(), proprietes.secretKey()).build(), proprietes.bucket(), chiffrement);
    }

    StockageMinioChiffre(MinioClient minio, String compartiment, ChiffrementPort chiffrement) {
        this.minio = minio;
        this.compartiment = compartiment;
        this.chiffrement = chiffrement;
    }

    @Override
    public void enregistrer(String cle, byte[] contenu) {
        byte[] chiffre = chiffrement.chiffrer(contenu);
        executer(() -> {
            preparerCompartiment();
            minio.putObject(PutObjectArgs.builder().bucket(compartiment).object(objet(cle))
                    .stream(new ByteArrayInputStream(chiffre), chiffre.length, -1)
                    .contentType("application/octet-stream").build());
            return null;
        }, "Écriture du document impossible");
    }

    @Override
    public byte[] lire(String cle) {
        byte[] chiffre = executer(() -> {
            try (InputStream flux = minio.getObject(GetObjectArgs.builder().bucket(compartiment).object(objet(cle)).build())) {
                return flux.readAllBytes();
            }
        }, "Lecture du document impossible");
        return chiffrement.dechiffrer(chiffre);
    }

    private void preparerCompartiment() throws Exception {
        if (compartimentPret) {
            return;
        }
        if (!minio.bucketExists(BucketExistsArgs.builder().bucket(compartiment).build())) {
            minio.makeBucket(MakeBucketArgs.builder().bucket(compartiment).build());
        }
        compartimentPret = true;
    }

    /** Même règle que le stockage sur volume : pas de remontée hors du compartiment. */
    private static String objet(String cle) {
        if (cle == null || cle.isBlank() || cle.startsWith("/") || cle.contains("..")) {
            throw new IllegalArgumentException("Clé de document invalide");
        }
        return cle;
    }

    private interface Appel<T> {
        T executer() throws Exception;
    }

    private static <T> T executer(Appel<T> appel, String message) {
        try {
            return appel.executer();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(message + " (MinIO : " + e.getMessage() + ")", e);
        }
    }
}
