package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.ChauffeurExistant;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.FiltreChauffeurs;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;

public interface ChauffeurRepository {

    Optional<FicheChauffeur> findById(UUID id);

    /** Téléphone déjà normalisé ({@code +225…}). */
    Optional<FicheChauffeur> findByTelephone(String telephone);

    List<FicheChauffeur> rechercher(FiltreChauffeurs filtre);

    Map<String, UUID> idsParYangoDriverId(Collection<String> yangoDriverIds);

    void modifierCredit(UUID id, Long plafondPersonnalise, boolean retenueAutorisee);

    /** Lecture verrouillée par identifiant Yango, pour la synchronisation. */
    Optional<ChauffeurExistant> verrouillerParYangoDriverId(String yangoDriverId);

    UUID creerDepuisYango(ProfilChauffeurYango profil, String telephone, Instant maintenant);

    /** Met à jour la fiche ; {@code work_status_depuis} change seulement si le statut Yango change. */
    void mettreAJourDepuisYango(UUID id, ProfilChauffeurYango profil, String telephone, Instant maintenant);

    void enregistrerVehicule(UUID chauffeurId, ProfilChauffeurYango.VehiculeYango vehicule);
}
