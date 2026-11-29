package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.LocalDate;

/** Identité d'un chauffeur lue chez Yango, pour préremplir sa modification (ADR 0032). Lecture tracée. */
public record IdentiteChauffeurResponse(String prenom, String nom, String telephone, String numeroPermis,
                                        String permisPays, LocalDate permisDelivreLe, LocalDate permisExpireLe,
                                        LocalDate dateNaissance, LocalDate conduitDepuis) {
}
