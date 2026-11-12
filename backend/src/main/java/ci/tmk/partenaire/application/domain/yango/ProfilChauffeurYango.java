package ci.tmk.partenaire.application.domain.yango;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Projection minimale d'un profil Yango : seuls les champs nécessaires sont importés (section 11).
 */
public record ProfilChauffeurYango(
        String yangoDriverId,
        String prenom,
        String nom,
        List<String> telephones,
        String permisNormalise,
        String workStatus,
        String currentStatus,
        String workRuleId,
        Long solde,
        Long limiteSolde,
        OffsetDateTime creeLe,
        OffsetDateTime majLe,
        VehiculeYango vehicule) {

    public record VehiculeYango(String yangoCarId, String immatriculation, String marque, String modele) {
    }
}
