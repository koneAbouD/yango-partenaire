package ci.tmk.keycloak.otp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CodeOtpTest {

    @Test
    void genereUnCodeNumeriqueDeLaLongueurDemandee() {
        assertTrue(CodeOtp.generer(6).matches("[0-9]{6}"));
    }

    @Test
    void verifieLeCodeParEmpreinteSalee() {
        String sel = CodeOtp.sel();
        String empreinte = CodeOtp.empreinte("123456", sel);
        assertTrue(CodeOtp.verifier(" 123456 ", sel, empreinte));
        assertFalse(CodeOtp.verifier("654321", sel, empreinte));
        assertFalse(CodeOtp.verifier("123456", CodeOtp.sel(), empreinte));
        assertFalse(CodeOtp.verifier(null, sel, empreinte));
    }

    @Test
    void normaliseLesNumerosIvoiriens() {
        assertEquals("+2250701020304", CodeOtp.normaliserTelephone("07 01 02 03 04"));
        assertEquals("+2250701020304", CodeOtp.normaliserTelephone("00225 07 01 02 03 04"));
        assertEquals("+2250701020304", CodeOtp.normaliserTelephone("+225 07-01-02-03-04"));
        assertNull(CodeOtp.normaliserTelephone("abc"));
        assertNull(CodeOtp.normaliserTelephone(null));
    }

    @Test
    void masqueLeNumero() {
        assertEquals("••••••••••0304", SmsOtpAuthenticator.masquer("+2250701020304"));
    }
}
