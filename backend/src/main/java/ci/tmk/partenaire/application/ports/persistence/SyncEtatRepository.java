package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ci.tmk.partenaire.application.domain.yango.FluxSync;
import ci.tmk.partenaire.application.domain.yango.SyncEtat;

/** Table {@code sync_etat}. Les écritures sont indépendantes de toute transaction en cours. */
public interface SyncEtatRepository {

    Optional<SyncEtat> findByFlux(FluxSync flux);

    List<SyncEtat> findAll();

    void enregistrerSucces(FluxSync flux, Instant fenetreDebut, Instant fenetreFin, String curseur, Instant maintenant);

    void enregistrerErreur(FluxSync flux, String erreur, Instant maintenant);
}
