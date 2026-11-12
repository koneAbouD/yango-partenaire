package ci.tmk.partenaire.application.domain.prospection;

import java.time.LocalDate;

/** Données envoyées à Yango pour créer le profil d'un chauffeur inscrit (section 6.2, étape 4). */
public record ProfilChauffeurACreer(String prenom, String nom, String telephone, String permisPays,
                                    String numeroPermis, LocalDate permisDelivreLe, LocalDate permisExpireLe,
                                    LocalDate dateNaissance, LocalDate conduitDepuis, LocalDate dateEmbauche,
                                    String workRuleId, String limiteSolde) {
}
