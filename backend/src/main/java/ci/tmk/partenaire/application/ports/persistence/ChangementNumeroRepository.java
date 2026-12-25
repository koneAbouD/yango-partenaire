package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.AncienNumero;
import ci.tmk.partenaire.application.domain.chauffeur.DemandeChangementNumero.Statut;

/** Demandes de changement de numéro (ADR 0037). */
public interface ChangementNumeroRepository {

    void inserer(DemandeChangementNumero demande);

    Optional<DemandeChangementNumero> parIdVerrouille(UUID id);

    /** La plus récente demande du chauffeur, quel que soit son statut. */
    Optional<DemandeChangementNumero> derniere(UUID chauffeurId);

    /** Demande ouverte ({@code EN_ATTENTE} ou {@code EN_COURS}) visant déjà ce nouveau numéro. */
    boolean nouveauNumeroReserve(String telephone);

    /** Date du dernier changement effectif du chauffeur. */
    Optional<Instant> dernierChangement(UUID chauffeurId);

    /** Demandes à traiter, les plus anciennes d'abord. */
    List<DemandeChangementNumero> ouvertes(Instant maintenant);

    /** Passe en {@code EXPIREE} les demandes restées sans réponse. */
    void expirer(Instant maintenant);

    void changerStatut(UUID id, Statut statut, Instant date, String par, String motif);

    /** Réserve la demande le temps d'écrire chez Yango. */
    void mettreEnCours(UUID id, AncienNumero ancienNumero, String motif, Instant date, String par);

    /** L'écriture chez Yango a échoué : la demande redevient à traiter. */
    void remettreEnAttente(UUID id, Instant reserveeLe);

    /** Demandes faites par le chauffeur dans l'application, annulées comprises. */
    int compterDuChauffeur(UUID chauffeurId, Instant depuis);

    void enregistrerEssai(UUID id, int essais);
}
