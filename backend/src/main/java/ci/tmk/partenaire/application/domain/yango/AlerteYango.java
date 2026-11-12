package ci.tmk.partenaire.application.domain.yango;

import java.util.UUID;

/** Situation qui demande l'attention d'un gestionnaire ou de l'administrateur. */
public record AlerteYango(String code, String message, UUID operationId) {
}
