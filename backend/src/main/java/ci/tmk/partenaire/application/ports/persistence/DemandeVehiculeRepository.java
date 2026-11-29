package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.DemandeVehicule;

/** Demandes de nouveau véhicule des prospecteurs (ADR 0025). */
public interface DemandeVehiculeRepository {

    void inserer(DemandeVehicule demande);

    /** Demandes en attente, la plus ancienne d'abord, avec les noms du chauffeur et du prospecteur. */
    List<DemandeVehicule> enAttente();

    /** Demandes dont le statut est l'un de {@code statuts} (toutes si vide), la plus récente d'abord. */
    List<DemandeVehicule> rechercher(Set<DemandeVehicule.Statut> statuts, int limite);

    Optional<DemandeVehicule> parIdVerrouille(UUID id);

    /** Dernière demande d'un dossier, quel que soit son statut. */
    Optional<DemandeVehicule> derniere(UUID inscriptionId);

    boolean enAttentePourPlaque(String immatriculation);

    void decider(UUID id, DemandeVehicule.Statut statut, String par, Instant le, String motif, String yangoCarId);
}
