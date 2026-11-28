package ci.tmk.partenaire.infrastructure.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * MinIO partagé avec VTC Manager (même instance, compartiment propre à Partenaire). Utilisé quand
 * {@code prospection.stockage=minio}.
 */
@ConfigurationProperties(prefix = "app.minio")
public record MinioProperties(String endpoint, String accessKey, String secretKey,
                              @DefaultValue("partenaire-documents") String bucket) {
}
