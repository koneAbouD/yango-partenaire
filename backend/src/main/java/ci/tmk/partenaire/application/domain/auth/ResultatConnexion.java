package ci.tmk.partenaire.application.domain.auth;

import java.time.Instant;
import java.util.UUID;

/** Issue d'une connexion par numéro : session ouverte, ou validation attendue sur ce nouveau téléphone. */
public sealed interface ResultatConnexion {

    record Ouverte(Jetons jetons) implements ResultatConnexion {
    }

    /**
     * @param jetonSuivi remis une seule fois, à la création : le téléphone le présente pour suivre la demande
     */
    record EnAttente(UUID demandeId, String jetonSuivi, Valideur valideur, Instant expireLe,
                     MotifDemandeConnexion motif)
            implements ResultatConnexion {
    }
}
