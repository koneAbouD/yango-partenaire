package ci.tmk.partenaire.interfaces.rest.prospection.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DocumentResponse(UUID id, String type, String contentType, int taille, BigDecimal latitude,
                               BigDecimal longitude, Instant prisLe) {
}
