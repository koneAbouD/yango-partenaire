package ci.tmk.partenaire.infrastructure.stockage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import ci.tmk.partenaire.application.ports.securite.ChiffrementPort;
import ci.tmk.partenaire.application.ports.stockage.StockageDocuments;
import ci.tmk.partenaire.infrastructure.config.properties.ProspectionProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stockage des documents sur un volume, chiffrés (AES-GCM) avant écriture ({@code prospection.stockage=fichiers},
 * par défaut). En production, le MinIO partagé avec VTC Manager prend le relais ({@link StockageMinioChiffre}).
 */
@Component
@ConditionalOnProperty(name = "prospection.stockage", havingValue = "fichiers", matchIfMissing = true)
class StockageFichiersChiffres implements StockageDocuments {

    private final Path racine;
    private final ChiffrementPort chiffrement;

    StockageFichiersChiffres(ProspectionProperties proprietes, ChiffrementPort chiffrement) {
        this.racine = Path.of(proprietes.repertoireDocuments()).toAbsolutePath().normalize();
        this.chiffrement = chiffrement;
    }

    @Override
    public void enregistrer(String cle, byte[] contenu) {
        Path fichier = chemin(cle);
        try {
            Files.createDirectories(fichier.getParent());
            Files.write(fichier, chiffrement.chiffrer(contenu));
        } catch (IOException e) {
            throw new UncheckedIOException("Écriture du document impossible", e);
        }
    }

    @Override
    public byte[] lire(String cle) {
        try {
            return chiffrement.dechiffrer(Files.readAllBytes(chemin(cle)));
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture du document impossible", e);
        }
    }

    private Path chemin(String cle) {
        Path fichier = racine.resolve(cle).normalize();
        if (!fichier.startsWith(racine)) {
            throw new IllegalArgumentException("Clé de document invalide");
        }
        return fichier;
    }
}
