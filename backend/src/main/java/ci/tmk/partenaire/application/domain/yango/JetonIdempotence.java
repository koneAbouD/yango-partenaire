package ci.tmk.partenaire.application.domain.yango;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import ci.tmk.partenaire.application.domain.yango.TypeOperationYango;

/**
 * Jeton {@code X-Idempotency-Token} déterministe (16–64 caractères ASCII) dérivé de l'opération interne,
 * ex. {@code avance-<uuid sans tirets>}. Une relance administrative (après un échec définitif) change le jeton.
 */
public final class JetonIdempotence {

    private static final int LONGUEUR_MIN = 16;
    private static final int LONGUEUR_MAX = 64;

    private JetonIdempotence() {
    }

    public static String pour(TypeOperationYango type, String refInterne, int relance) {
        String base = type.prefixeJeton() + "-" + refInterne.replace("-", "");
        String jeton = relance == 0 ? base : base + "-r" + relance;
        if (jeton.length() >= LONGUEUR_MIN && jeton.length() <= LONGUEUR_MAX && jeton.matches("[A-Za-z0-9-]+")) {
            return jeton;
        }
        return type.prefixeJeton() + "-" + sha256(refInterne + "#" + relance).substring(0, 40);
    }

    private static String sha256(String valeur) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(valeur.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
