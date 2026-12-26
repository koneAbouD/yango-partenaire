package ci.tmk.partenaire.application.domain.auth;

import java.time.Instant;
import java.util.UUID;

/**
 * Connexion par numéro en attente de validation : téléphone jamais vu (ADR 0017) ou code oublié (ADR 0041).
 *
 * @param appareil       libellé lisible de l'appareil (« Android »…), pour le valideur
 * @param roleDemandeur  {@code CHAUFFEUR} ou {@code PROSPECTEUR}
 * @param empreinteJeton empreinte du jeton de suivi : seul le téléphone qui l'a reçu récupère la session
 */
public record DemandeConnexion(UUID id, String telephone, String appareilId, String appareil, String nomDemandeur,
                               String roleDemandeur, Valideur valideur, String empreinteJeton,
                               StatutDemandeConnexion statut, Instant creeLe, Instant expireLe, Instant decideLe,
                               String decidePar, MotifDemandeConnexion motif) {

    public boolean codeOublie() {
        return motif == MotifDemandeConnexion.CODE_OUBLIE;
    }

    public boolean expiree(Instant maintenant) {
        return !maintenant.isBefore(expireLe);
    }

    /** En attente et encore dans les temps. */
    public boolean ouverte(Instant maintenant) {
        return statut == StatutDemandeConnexion.EN_ATTENTE && !expiree(maintenant);
    }
}
