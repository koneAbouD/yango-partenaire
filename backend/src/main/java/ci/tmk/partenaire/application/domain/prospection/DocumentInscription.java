package ci.tmk.partenaire.application.domain.prospection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Photo prise dans l'application, géolocalisée et horodatée ; contenu chiffré au repos. */
public record DocumentInscription(UUID id, UUID inscriptionId, TypeDocument type, String cleStockage,
                                  String contentType, int taille, BigDecimal latitude, BigDecimal longitude,
                                  Instant prisLe) {
}
