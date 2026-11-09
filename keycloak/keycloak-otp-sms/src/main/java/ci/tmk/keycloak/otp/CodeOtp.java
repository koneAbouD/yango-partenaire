package ci.tmk.keycloak.otp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Génération et vérification des codes OTP. Seule l'empreinte (SHA-256 salée) est conservée dans la session
 * d'authentification ; la comparaison est en temps constant.
 */
final class CodeOtp {

    private static final SecureRandom ALEA = new SecureRandom();

    private CodeOtp() {
    }

    static String generer(int longueur) {
        StringBuilder code = new StringBuilder(longueur);
        for (int i = 0; i < longueur; i++) {
            code.append(ALEA.nextInt(10));
        }
        return code.toString();
    }

    static String sel() {
        byte[] sel = new byte[16];
        ALEA.nextBytes(sel);
        return HexFormat.of().formatHex(sel);
    }

    static String empreinte(String code, String sel) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest((sel + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean verifier(String saisi, String sel, String empreinteAttendue) {
        if (saisi == null || sel == null || empreinteAttendue == null) {
            return false;
        }
        return MessageDigest.isEqual(empreinte(saisi.trim(), sel).getBytes(StandardCharsets.UTF_8),
                empreinteAttendue.getBytes(StandardCharsets.UTF_8));
    }

    /** Normalise un numéro ivoirien : chiffres seuls, préfixe +225 ajouté aux numéros locaux à 10 chiffres. */
    static String normaliserTelephone(String saisi) {
        if (saisi == null) {
            return null;
        }
        String chiffres = saisi.replaceAll("[^0-9+]", "");
        if (chiffres.startsWith("00")) {
            chiffres = "+" + chiffres.substring(2);
        }
        if (chiffres.matches("[0-9]{10}")) {
            chiffres = "+225" + chiffres;
        }
        return chiffres.matches("\\+[0-9]{8,15}") ? chiffres : null;
    }
}
