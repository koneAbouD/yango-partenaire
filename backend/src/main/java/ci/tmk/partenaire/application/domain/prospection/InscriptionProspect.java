package ci.tmk.partenaire.application.domain.prospection;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Dossier d'inscription ; les données personnelles restent chiffrées (seul le téléphone masqué est lisible). */
public record InscriptionProspect(
        UUID id,
        UUID prospecteurId,
        StatutInscription statut,
        String prenom,
        String nom,
        String telephoneMasque,
        String permisPays,
        LocalDate permisDelivreLe,
        LocalDate permisExpireLe,
        LocalDate dateNaissance,
        LocalDate conduitDepuis,
        BigDecimal latitude,
        BigDecimal longitude,
        String appareilId,
        Instant saisieLe,
        Instant soumiseLe,
        List<String> signauxFraude,
        String traiteePar,
        Instant traiteeLe,
        String motif,
        UUID operationYangoId,
        String erreurYango,
        UUID chauffeurId,
        Instant profilCreeLe,
        VehiculeACreer vehicule,
        String vehiculeYangoCarId,
        String vehiculeErreur,
        List<DocumentInscription> documents) {

    public String nomComplet() {
        return (prenom + " " + nom).trim();
    }
}
