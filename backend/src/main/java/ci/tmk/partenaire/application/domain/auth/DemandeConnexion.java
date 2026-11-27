package ci.tmk.partenaire.application.domain.auth;

import java.time.Instant;
import java.util.UUID;

/**
 * Connexion par numéro sur un téléphone jamais vu, en attente de validation (ADR 0017).
 *
 * @param appareil       libellé lisible de l'appareil (« Android »…), pour le valideur
 * @param roleDemandeur  {@code CHAUFFEUR} ou {@code PROSPECTEUR}
 * @param empreinteJeton empreinte du jeton de suivi : seul le téléphone qui l'a reçu récupère la session
 */
public record DemandeConnexion(UUID id, String telephone, String appareilId, String appareil, String nomDemandeur,
                               String roleDemandeur, Valideur valideur, String empreinteJeton,
                               StatutDemandeConnexion statut, Instant creeLe, Instant expireLe, Instant decideLe,
                               String decidePar) {

    public boolean expiree(Instant maintenant) {
        return !maintenant.isBefore(expireLe);
    }

    /** En attente et encore dans les temps. */
    public boolean ouverte(Instant maintenant) {
        return statut == StatutDemandeConnexion.EN_ATTENTE && !expiree(maintenant);
    }
}
