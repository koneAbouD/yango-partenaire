package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;

public interface RecompenseRepository {

    /**
     * Insère la récompense sauf si elle existe déjà (même règle, chauffeur et période ; même filleul ; même mois
     * de cashback).
     *
     * @return {@code false} si elle existait
     */
    boolean inserer(Recompense recompense);

    Optional<Recompense> findById(UUID id);

    Optional<Recompense> verrouiller(UUID id);

    Optional<Recompense> findByOperationYangoPourMiseAJour(UUID operationId);

    List<Recompense> rechercher(StatutRecompense statut, UUID chauffeurId, int limite);

    void changerStatut(UUID id, StatutRecompense statut, String par, String motif);

    void marquerVersementEnCours(UUID id, UUID operationYangoId);

    void marquerVersee(UUID id, Instant le);

    /** Une promotion non cumulable, ou toute promotion si {@code toutes}, couvre-t-elle déjà cette période ? */
    boolean promotionExclusive(UUID chauffeurId, LocalDate debut, LocalDate fin, boolean toutes);
}
