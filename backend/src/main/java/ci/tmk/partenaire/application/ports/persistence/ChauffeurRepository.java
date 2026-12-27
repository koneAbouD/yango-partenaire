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
import ci.tmk.partenaire.application.domain.chauffeur.AffectationVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.ChangementVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;

public interface ChauffeurRepository {

    Optional<FicheChauffeur> findById(UUID id);

    /** Téléphone déjà normalisé ({@code +225…}). */
    Optional<FicheChauffeur> findByTelephone(String telephone);

    List<FicheChauffeur> rechercher(FiltreChauffeurs filtre);

    Map<String, UUID> idsParYangoDriverId(Collection<String> yangoDriverIds);

    void modifierCredit(UUID id, Long plafondPersonnalise, boolean retenueAutorisee);

    /** Identité de la fiche après une modification (ADR 0026) ; {@code permisNormalise} {@code null} : inchangé. */
    void modifierIdentite(UUID id, String prenom, String nom, String telephone, String permisNormalise);

    /** Numéro de permis normalisé de la fiche, s'il est connu. */
    Optional<String> permisDe(UUID id);

    /**
     * Autre chauffeur du parc que {@code sauf} portant ce téléphone ou ce permis normalisé ; une valeur
     * {@code null} est ignorée.
     */
    Optional<FicheChauffeur> autreChauffeurAvec(String telephone, String permisNormalise, UUID sauf);

    /** Lecture verrouillée par identifiant Yango, pour la synchronisation. */
    Optional<ChauffeurExistant> verrouillerParYangoDriverId(String yangoDriverId);

    UUID creerDepuisYango(ProfilChauffeurYango profil, String telephone, Instant maintenant);

    /** Met à jour la fiche ; {@code work_status_depuis} change seulement si le statut Yango change. */
    void mettreAJourDepuisYango(UUID id, ProfilChauffeurYango profil, String telephone, Instant maintenant);

    /** Véhicule courant du chauffeur ; {@code null} : le chauffeur n'en a plus (les anciens sont détachés). */
    void enregistrerVehicule(UUID chauffeurId, ProfilChauffeurYango.VehiculeYango vehicule);

    Optional<Vehicule> vehiculeDe(UUID chauffeurId);

    /** Plaque, marque et modèle du véhicule mis à jour chez chacun de ses chauffeurs (ADR 0031). */
    void actualiserVehicule(Vehicule vehicule);

    /** Chauffeurs actifs liés au véhicule {@code yangoCarId} (véhicule partagé), sauf {@code sauf}. */
    List<FicheChauffeur> autresConducteurs(String yangoCarId, UUID sauf);

    void enregistrerChangementVehicule(UUID chauffeurId, ChangementVehicule changement);

    /** Changements de véhicule du chauffeur, du plus récent au plus ancien. */
    List<ChangementVehicule> changementsVehicule(UUID chauffeurId, int limite);

    /** Changements faits dans l'application (chauffeur ou son prospecteur) depuis {@code depuis} ; ni gestion, ni Yango. */
    int compterChangementsVehicule(UUID chauffeurId, Instant depuis);

    /** Chauffeurs liés au véhicule {@code yangoCarId}, quel que soit leur statut (ADR 0031). */
    List<FicheChauffeur> chauffeursDuVehicule(String yangoCarId);

    /** Prises et départs du véhicule {@code yangoCarId}, du plus récent au plus ancien (ADR 0031). */
    List<AffectationVehicule> affectationsDuVehicule(String yangoCarId, int limite);

    /** Chauffeur du parc portant ce téléphone ou ce numéro de permis normalisé (contrôle de doublon). */
    Optional<FicheChauffeur> findByTelephoneOuPermis(String telephone, String permisNormalise);

    /**
     * Fiche d'un chauffeur dont le profil vient d'être créé chez Yango par une inscription. Si la synchronisation
     * l'a déjà importé, la fiche existante est rattachée au prospecteur.
     */
    UUID enregistrerDepuisInscription(String yangoDriverId, String prenom, String nom, String telephone,
                                      String permisNormalise, UUID prospecteurId, Instant maintenant);
}
