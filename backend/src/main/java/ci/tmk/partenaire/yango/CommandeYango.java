package ci.tmk.partenaire.yango;

import java.time.Instant;

/** Course : statut {@code complete}, {@code cancelled}, {@code failed}… */
public record CommandeYango(String orderId, String yangoDriverId, String statut, Instant bookedAt, Instant endedAt,
                            Long prix, String modePaiement, String categorie) {
}
