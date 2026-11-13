package ci.tmk.partenaire.infrastructure.securite;

import ci.tmk.partenaire.application.ports.auth.EmpreinteOtp;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** BCrypt : un code de 6 chiffres volé avec la base reste coûteux à retrouver avant son expiration. */
@Component
class EmpreinteOtpBcrypt implements EmpreinteOtp {

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(10);

    @Override
    public String empreinte(String code) {
        return bcrypt.encode(code);
    }

    @Override
    public boolean correspond(String code, String empreinte) {
        return bcrypt.matches(code, empreinte);
    }
}
