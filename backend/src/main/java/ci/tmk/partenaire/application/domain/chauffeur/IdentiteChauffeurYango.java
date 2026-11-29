package ci.tmk.partenaire.application.domain.chauffeur;

import java.time.LocalDate;

/**
 * Identité d'un chauffeur telle que Yango la tient ({@code person} du profil), pour préremplir le formulaire de
 * modification du back-office (ADR 0032). Données personnelles en clair : leur lecture est tracée.
 *
 * @param permisPays code pays à trois lettres ({@code civ})
 */
public record IdentiteChauffeurYango(String prenom, String nom, String telephone, String numeroPermis,
                                     String permisPays, LocalDate permisDelivreLe, LocalDate permisExpireLe,
                                     LocalDate dateNaissance, LocalDate conduitDepuis) {
}
