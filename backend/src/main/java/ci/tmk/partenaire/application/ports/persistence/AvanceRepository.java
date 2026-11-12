package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.AvanceOuverte;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;

/** Avances et leurs échéances. */
public interface AvanceRepository {

    void inserer(UUID id, UUID chauffeurId, long montant, String niveau, String par, String cleIdempotence);

    Optional<Avance> findById(UUID id);

    /** {@code SELECT … FOR UPDATE} jusqu'à la fin de la transaction appelante. */
    Optional<Avance> findByIdPourMiseAJour(UUID id);

    Optional<Avance> findByOperationYangoPourMiseAJour(UUID operationId);

    Optional<UUID> findIdByCleIdempotence(String cle);

    List<Avance> rechercher(UUID chauffeurId, StatutAvance statut, int limite);

    void changerStatut(UUID id, StatutAvance statut);

    /**
     * Met à jour des colonnes de l'avance ({@code colonne → valeur}) ; {@code maj_le} est rafraîchi.
     * Les valeurs {@link Instant} sont converties en horodatage.
     */
    void mettreAJour(UUID id, Map<String, Object> colonnes);

    void insererEcheance(UUID avanceId, int rang, long montant, Instant date);

    void annulerEcheancesOuvertes(UUID avanceId);

    boolean aDetteEnContentieux(UUID chauffeurId);

    /** Avances ouvertes non encore en contentieux, verrouillées. */
    List<AvanceOuverte> avancesOuvertesPourMiseAJour(UUID chauffeurId);

    /** Passe les avances en cours ou partiellement remboursées en {@code EN_RETARD}. */
    void marquerEnRetard(List<UUID> avanceIds);

    void marquerContentieuxPropose(UUID avanceId);

    void passerEnContentieux(UUID avanceId);
}
