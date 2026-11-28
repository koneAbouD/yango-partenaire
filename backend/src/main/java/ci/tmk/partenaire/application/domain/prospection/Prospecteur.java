package ci.tmk.partenaire.application.domain.prospection;

import java.time.Instant;
import java.util.UUID;

/**
 * @param type            {@code INDEPENDANT} (100 % variable) ou {@code SALARIE}
 * @param statut          {@code ACTIF} ou {@code SUSPENDU}
 * @param creationDirecte chauffeurs validés d'office et véhicules ajoutés sans demande (ADR 0025)
 */
public record Prospecteur(UUID id, String nom, String telephone, UUID superviseurId, String statut, String type,
                          Instant creeLe, boolean creationDirecte) {

    public boolean actif() {
        return "ACTIF".equals(statut);
    }
}
