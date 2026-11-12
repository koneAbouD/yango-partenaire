package ci.tmk.partenaire.application.domain.yango;

import java.util.UUID;

/**
 * Publié quand Yango confirme ({@code success}) ou rejette ({@code fail}) une opération. Les modules métier
 * ne passent leurs écritures comptables qu'à la réception d'un succès (section 3.3).
 */
public record OperationYangoTerminee(
        UUID operationId,
        TypeOperationYango type,
        UUID chauffeurId,
        String refInterne,
        long montant,
        boolean succes,
        String reference,
        String motifEchec) {
}
