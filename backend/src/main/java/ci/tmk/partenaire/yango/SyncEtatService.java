package ci.tmk.partenaire.yango;

import java.time.Instant;
import java.util.List;

/** Table {@code sync_etat} : dernier curseur, dernière fenêtre et dernier succès par flux (section 3.4). */
public interface SyncEtatService {

    SyncEtat lire(FluxSync flux);

    List<SyncEtat> tous();

    void enregistrerSucces(FluxSync flux, Instant fenetreDebut, Instant fenetreFin, String curseur);

    void enregistrerErreur(FluxSync flux, String erreur);
}
