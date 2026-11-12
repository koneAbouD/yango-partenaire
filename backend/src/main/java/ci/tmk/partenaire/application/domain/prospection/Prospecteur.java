package ci.tmk.partenaire.application.domain.prospection;

import java.time.Instant;
import java.util.UUID;

/** @param type {@code INDEPENDANT} (100 % variable) ou {@code SALARIE} ; @param statut {@code ACTIF} ou {@code SUSPENDU} */
public record Prospecteur(UUID id, String nom, String telephone, UUID superviseurId, String statut, String type,
                          Instant creeLe) {

    public boolean actif() {
        return "ACTIF".equals(statut);
    }
}
