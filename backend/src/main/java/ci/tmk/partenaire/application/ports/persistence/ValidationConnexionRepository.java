package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.DemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.StatutDemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.Valideur;

/** Appareils validés et demandes de connexion sur un nouveau téléphone (ADR 0017). */
public interface ValidationConnexionRepository {

    boolean appareilConnu(String telephone, String appareilId);

    void enregistrerAppareil(String telephone, String appareilId, Instant date, String validePar);

    /** Retire l'autorisation de ce seul téléphone pour ce numéro (code oublié, ADR 0041). */
    void oublierAppareil(String telephone, String appareilId);

    /**
     * N'autorise plus que ce téléphone pour ce numéro (ADR 0042) et clôt les demandes des autres. Renvoie le nombre de
     * téléphones retirés.
     */
    int garderSeulAppareil(String telephone, String appareilId);

    /** Ce téléphone a déjà eu une session sous ce numéro. */
    boolean appareilDejaUtilise(String telephone, String appareilId);

    /** Retire tous les téléphones autorisés de ce numéro et clôt ses connexions en attente (ADR 0037). */
    void oublierAppareils(String telephone);

    /**
     * Valideur d'une connexion : le prospecteur qui a inscrit le chauffeur, sinon le superviseur du prospecteur ;
     * vide s'il n'y en a pas (la gestion valide alors).
     */
    Optional<Valideur> valideurProspecteur(String telephone);

    void inserer(DemandeConnexion demande);

    /** Clôt les demandes encore en attente pour ce numéro et cet appareil (une nouvelle les remplace). */
    void remplacerEnAttente(String telephone, String appareilId);

    Optional<DemandeConnexion> parIdVerrouille(UUID id);

    void changerStatut(UUID id, StatutDemandeConnexion statut, Instant decideLe, String decidePar);

    /** Demandes en attente non expirées : celles d'un prospecteur valideur, ou toutes celles de la gestion. */
    List<DemandeConnexion> enAttentePourProspecteur(UUID prospecteurId, Instant maintenant);

    List<DemandeConnexion> enAttentePourGestion(Instant maintenant);
}
