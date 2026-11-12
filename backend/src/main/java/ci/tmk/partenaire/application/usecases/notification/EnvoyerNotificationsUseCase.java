package ci.tmk.partenaire.application.usecases.notification;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.domain.notification.NotificationAEnvoyer;
import ci.tmk.partenaire.application.domain.notification.ParametresNotification;
import ci.tmk.partenaire.application.ports.notification.EnvoyeurCanal;
import ci.tmk.partenaire.application.ports.persistence.NotificationRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Envoi de la file : chaque notification est retentée selon les délais configurés, puis abandonnée. */
public class EnvoyerNotificationsUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(EnvoyerNotificationsUseCase.class);

    private final NotificationRepository notifications;
    private final Map<Canal, EnvoyeurCanal> envoyeurs;
    private final ExecuteurTransactionnel transaction;
    private final ParametresNotification conf;
    private final Clock horloge;

    public EnvoyerNotificationsUseCase(NotificationRepository notifications, List<EnvoyeurCanal> envoyeurs,
                                       ExecuteurTransactionnel transaction, ParametresNotification conf, Clock horloge) {
        this.notifications = notifications;
        this.envoyeurs = envoyeurs.stream().collect(Collectors.toMap(EnvoyeurCanal::canal, Function.identity(),
                (a, b) -> b));
        this.transaction = transaction;
        this.conf = conf;
        this.horloge = horloge;
    }

    /** @return nombre de notifications traitées */
    public int executer() {
        List<NotificationAEnvoyer> lot = transaction.executer(
                () -> notifications.aEnvoyer(horloge.instant(), conf.tailleLot()));
        lot.forEach(this::envoyer);
        return lot.size();
    }

    private void envoyer(NotificationAEnvoyer n) {
        EnvoyeurCanal envoyeur = envoyeurs.get(n.canal());
        try {
            if (envoyeur == null) {
                throw new IllegalStateException("Aucun fournisseur pour le canal " + n.canal());
            }
            List<String> jetons = n.canal() == Canal.PUSH && n.destinataireType() == Destinataire.Type.CHAUFFEUR
                    ? transaction.executer(() -> notifications.jetonsPush(UUID.fromString(n.destinataireId())))
                    : List.of();
            envoyeur.envoyer(n.telephone(), jetons, n.titre(), n.contenu());
            transaction.executer(() -> notifications.marquerEnvoyee(n.id()));
        } catch (RuntimeException e) {
            int tentatives = n.tentatives() + 1;
            List<Duration> delais = conf.delaisTentatives();
            boolean abandon = tentatives > delais.size();
            LOG.warn("Notification {} ({}) non envoyée, tentative {} : {}", n.id(), n.canal(), tentatives, e.getMessage());
            transaction.executer(() -> notifications.reprogrammer(n.id(), abandon, tentatives, e.getMessage(),
                    horloge.instant().plus(delais.get(Math.min(tentatives - 1, delais.size() - 1)))));
        }
    }
}
