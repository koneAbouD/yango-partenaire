package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param id        identifiant généré par l'application (saisie hors ligne) : un renvoi ne crée pas de doublon
 * @param saisieLe  heure de saisie sur le téléphone
 */
public record InscriptionRequest(@NotNull UUID id, @NotBlank @Size(max = 200) String prenom,
                                 @NotBlank @Size(max = 200) String nom, @NotBlank String telephone,
                                 @NotBlank String numeroPermis, @NotBlank String numeroPiece,
                                 @Size(max = 3) String permisPays, @NotNull LocalDate permisDelivreLe,
                                 @NotNull LocalDate permisExpireLe, LocalDate dateNaissance, LocalDate conduitDepuis,
                                 BigDecimal latitude, BigDecimal longitude, @Size(max = 100) String appareilId,
                                 @NotNull Instant saisieLe) {
}
