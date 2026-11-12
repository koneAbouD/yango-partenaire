package ci.tmk.partenaire.infrastructure.securite;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import ci.tmk.partenaire.application.ports.securite.ChiffrementPort;
import ci.tmk.partenaire.infrastructure.config.properties.ProspectionProperties;
import org.springframework.stereotype.Component;

/**
 * AES-256-GCM (IV aléatoire de 12 octets préfixé au contenu) et HMAC-SHA256. Les clés sont dérivées par SHA-256
 * des secrets fournis par l'environnement ; elles ne sont jamais journalisées.
 */
@Component
class ChiffrementAesGcm implements ChiffrementPort {

    private static final int IV = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec cleChiffrement;
    private final SecretKeySpec cleEmpreinte;
    private final SecureRandom alea = new SecureRandom();

    ChiffrementAesGcm(ProspectionProperties proprietes) {
        this.cleChiffrement = new SecretKeySpec(sha256(exiger(proprietes.cleChiffrement(), "prospection.cle-chiffrement")), "AES");
        this.cleEmpreinte = new SecretKeySpec(sha256(exiger(proprietes.cleEmpreinte(), "prospection.cle-empreinte")), "HmacSHA256");
    }

    @Override
    public String chiffrer(String valeur) {
        return Base64.getEncoder().encodeToString(chiffrer(valeur.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public String dechiffrer(String valeurChiffree) {
        return new String(dechiffrer(Base64.getDecoder().decode(valeurChiffree)), StandardCharsets.UTF_8);
    }

    @Override
    public byte[] chiffrer(byte[] contenu) {
        try {
            byte[] iv = new byte[IV];
            alea.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, cleChiffrement, new GCMParameterSpec(TAG_BITS, iv));
            byte[] chiffre = cipher.doFinal(contenu);
            return ByteBuffer.allocate(IV + chiffre.length).put(iv).put(chiffre).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Chiffrement impossible", e);
        }
    }

    @Override
    public byte[] dechiffrer(byte[] contenuChiffre) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, cleChiffrement, new GCMParameterSpec(TAG_BITS, contenuChiffre, 0, IV));
            return cipher.doFinal(contenuChiffre, IV, contenuChiffre.length - IV);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Déchiffrement impossible (clé ou données altérées)", e);
        }
    }

    @Override
    public String empreinte(String valeurNormalisee) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(cleEmpreinte);
            return HexFormat.of().formatHex(mac.doFinal(valeurNormalisee.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Empreinte impossible", e);
        }
    }

    private static String exiger(String secret, String nom) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalStateException("Secret " + nom + " absent ou trop court (16 caractères minimum)");
        }
        return secret;
    }

    private static byte[] sha256(String secret) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
