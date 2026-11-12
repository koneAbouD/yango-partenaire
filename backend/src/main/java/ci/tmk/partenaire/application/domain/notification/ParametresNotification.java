package ci.tmk.partenaire.application.domain.notification;

import java.time.Duration;
import java.util.List;

public record ParametresNotification(List<Duration> delaisTentatives, int tailleLot, String lienPaiement) {
}
