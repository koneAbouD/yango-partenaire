package ci.tmk.partenaire.application.domain.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Jeton de suivi d'une demande de connexion (ADR 0017) : 256 bits aléatoires remis au seul téléphone demandeur.
 * Seule son empreinte SHA-256 est conservée ; vu son entropie, un hachage lent n'apporterait rien.
 */
public final class JetonSuivi {

    private static final SecureRandom ALEA = new SecureRandom();

    private JetonSuivi() {
    }

    public static String nouveau() {
        byte[] octets = new byte[32];
        ALEA.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }

    public static String empreinte(String jeton) {
        try {
            byte[] hache = MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hache);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    /** Comparaison en temps constant. */
    public static boolean correspond(String jeton, String empreinte) {
        return jeton != null && MessageDigest.isEqual(
                empreinte(jeton).getBytes(StandardCharsets.UTF_8), empreinte.getBytes(StandardCharsets.UTF_8));
    }
}
