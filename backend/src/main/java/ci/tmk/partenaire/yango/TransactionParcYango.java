package ci.tmk.partenaire.yango;

import java.time.Instant;

public record TransactionParcYango(String id, String yangoDriverId, String categorieId, long montant, Instant eventAt,
                                   String orderId, String description) {
}
