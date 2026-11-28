package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.request;

import java.time.LocalDate;

import ci.tmk.partenaire.application.domain.chauffeur.ModificationChauffeur;
import ci.tmk.partenaire.application.domain.common.Saisies;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Modification de l'identité d'un chauffeur (ADR 0026) : un champ absent reste inchangé. */
public record ModificationChauffeurRequest(
        @Size(max = 60) @Pattern(regexp = Saisies.NOM_PERSONNE, message = "lettres seulement") String prenom,
        @Size(max = 60) @Pattern(regexp = Saisies.NOM_PERSONNE, message = "lettres seulement") String nom,
        @Size(max = 20) @Pattern(regexp = Saisies.TELEPHONE, message = "numéro de téléphone attendu") String telephone,
        @Size(max = 30) @Pattern(regexp = Saisies.NUMERO_DOCUMENT, message = "lettres et chiffres, 3 à 30 caractères") String numeroPermis,
        @Size(max = 3) @Pattern(regexp = "^[A-Za-z]{3}$", message = "code pays à trois lettres") String permisPays,
        LocalDate permisDelivreLe, LocalDate permisExpireLe, LocalDate dateNaissance, LocalDate conduitDepuis) {

    public ModificationChauffeur versDomaine() {
        return new ModificationChauffeur(prenom, nom, telephone, numeroPermis, permisPays, permisDelivreLe,
                permisExpireLe, dateNaissance, conduitDepuis);
    }
}
