package ci.tmk.partenaire.application.domain.auth;

import java.time.Instant;
import java.util.UUID;

/** Code de connexion envoyé par WhatsApp ; seule son empreinte est conservée. */
public record CodeOtp(UUID id, String telephone, String empreinte, Instant expireLe, int tentatives,
                      boolean consomme, Instant creeLe) {

    public boolean utilisable(Instant maintenant, int tentativesMax) {
        return !consomme && maintenant.isBefore(expireLe) && tentatives < tentativesMax;
    }
}
