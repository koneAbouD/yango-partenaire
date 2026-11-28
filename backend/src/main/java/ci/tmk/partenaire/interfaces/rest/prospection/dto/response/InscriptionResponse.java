package ci.tmk.partenaire.interfaces.rest.prospection.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Dossier sans données personnelles en clair (téléphone masqué). */
public record InscriptionResponse(UUID id, UUID prospecteurId, String statut, String prenom, String nom,
                                  String telephoneMasque, String permisPays, LocalDate permisDelivreLe,
                                  LocalDate permisExpireLe, LocalDate dateNaissance, LocalDate conduitDepuis,
                                  BigDecimal latitude, BigDecimal longitude,
                                  Instant saisieLe, Instant soumiseLe, List<String> signauxFraude, String traiteePar,
                                  Instant traiteeLe, String motif, String erreurYango, UUID chauffeurId,
                                  Instant profilCreeLe, VehiculeInscriptionResponse vehicule,
                                  List<DocumentResponse> documents) {
}
