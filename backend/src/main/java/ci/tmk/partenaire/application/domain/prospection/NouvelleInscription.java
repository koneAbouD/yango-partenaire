package ci.tmk.partenaire.application.domain.prospection;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Dossier saisi par le prospecteur, éventuellement hors ligne : {@code id} est généré par l'application,
 * ce qui rend l'envoi idempotent ; {@code saisieLe} est l'heure de saisie sur le téléphone.
 */
public record NouvelleInscription(UUID id, String prenom, String nom, String telephone, String numeroPermis,
                                  String numeroPiece, String permisPays, LocalDate permisDelivreLe,
                                  LocalDate permisExpireLe, LocalDate dateNaissance, LocalDate conduitDepuis,
                                  BigDecimal latitude, BigDecimal longitude, String appareilId, Instant saisieLe) {
}
