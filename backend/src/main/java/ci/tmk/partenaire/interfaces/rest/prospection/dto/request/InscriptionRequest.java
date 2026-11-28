package ci.tmk.partenaire.interfaces.rest.prospection.dto.request;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param id        identifiant généré par l'application (saisie hors ligne) : un renvoi ne crée pas de doublon
 * @param saisieLe  heure de saisie sur le téléphone
 */
public record InscriptionRequest(@NotNull UUID id, @NotBlank @Size(max = 60) @Pattern(regexp = Saisies.NOM_PERSONNE, message = "lettres seulement") String prenom,
                                 @NotBlank @Size(max = 60) @Pattern(regexp = Saisies.NOM_PERSONNE, message = "lettres seulement") String nom,
                                 @NotBlank @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String telephone,
                                 @NotBlank @Pattern(regexp = Saisies.NUMERO_DOCUMENT, message = "lettres et chiffres, 3 à 30 caractères") String numeroPermis,
                                 @Pattern(regexp = Saisies.NUMERO_DOCUMENT, message = "lettres et chiffres, 3 à 30 caractères") String numeroPiece,
                                 @Pattern(regexp = "^[A-Za-z]{3}$", message = "code pays à trois lettres") String permisPays, @NotNull LocalDate permisDelivreLe,
                                 @NotNull LocalDate permisExpireLe, LocalDate dateNaissance, LocalDate conduitDepuis,
                                 BigDecimal latitude, BigDecimal longitude, @Size(max = 100) @Pattern(regexp = Saisies.IDENTIFIANT, message = "identifiant d'appareil invalide") String appareilId,
                                 @NotNull Instant saisieLe, @Valid VehiculeRequest vehicule) {
}
