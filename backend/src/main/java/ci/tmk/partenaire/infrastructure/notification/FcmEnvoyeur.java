package ci.tmk.partenaire.infrastructure.notification;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.ports.notification.EnvoyeurCanal;
import ci.tmk.partenaire.application.ports.persistence.NotificationRepository;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Canal PUSH par Firebase Cloud Messaging (repris de VTC Manager). Les jetons rejetés définitivement (application
 * désinstallée) sont retirés ; une panne d'ensemble lève une exception, donc une nouvelle tentative plus tard.
 */
class FcmEnvoyeur implements EnvoyeurCanal {

    private static final Logger LOG = LoggerFactory.getLogger(FcmEnvoyeur.class);

    /** Canal Android créé par le paquet `tmk_push` : un canal inconnu priverait la notification de son et priorité. */
    static final String CANAL_ANDROID = "vtc_notifications_default";

    /**
     * Type porté dans les données du message : `tmk_push` ignore un message sans type, et l'application ouvre alors
     * la page des notifications. Aucune autre donnée : le détail se lit une fois l'application déverrouillée.
     */
    static final String TYPE_MESSAGE = "NOTIFICATION";

    /** FCM plafonne un envoi groupé à 500 jetons. */
    private static final int TAILLE_LOT = 500;

    private static final Set<MessagingErrorCode> REJETS_DEFINITIFS =
            EnumSet.of(MessagingErrorCode.UNREGISTERED, MessagingErrorCode.INVALID_ARGUMENT);

    private final FirebaseMessaging messaging;
    private final NotificationRepository notifications;
    private final boolean dryRun;

    FcmEnvoyeur(FirebaseMessaging messaging, NotificationRepository notifications, boolean dryRun) {
        this.messaging = messaging;
        this.notifications = notifications;
        this.dryRun = dryRun;
    }

    @Override
    public Canal canal() {
        return Canal.PUSH;
    }

    @Override
    public void envoyer(String telephone, List<String> jetonsPush, String titre, String contenu) {
        if (jetonsPush.isEmpty()) {
            // Aucun appareil enregistré : rien à remettre, la notification reste dans l'historique.
            return;
        }
        List<String> invalides = new ArrayList<>();
        int succes = 0;
        for (int debut = 0; debut < jetonsPush.size(); debut += TAILLE_LOT) {
            List<String> lot = jetonsPush.subList(debut, Math.min(debut + TAILLE_LOT, jetonsPush.size()));
            try {
                BatchResponse reponse = messaging.sendEachForMulticast(message(lot, titre, contenu), dryRun);
                succes += reponse.getSuccessCount();
                List<SendResponse> reponses = reponse.getResponses();
                for (int i = 0; i < reponses.size(); i++) {
                    FirebaseMessagingException erreur = reponses.get(i).getException();
                    if (erreur != null && REJETS_DEFINITIFS.contains(erreur.getMessagingErrorCode())) {
                        invalides.add(lot.get(i));
                    }
                }
            } catch (FirebaseMessagingException e) {
                // Panne du lot entier (réseau, authentification) : aucun jeton n'est en cause.
                throw new IllegalStateException("Envoi FCM impossible : " + e.getMessage(), e);
            }
        }
        if (!invalides.isEmpty()) {
            LOG.info("{} jeton(s) d'appareil rejeté(s) par FCM, retirés", invalides.size());
            notifications.supprimerAppareils(invalides);
        }
        if (succes == 0 && invalides.size() < jetonsPush.size()) {
            throw new IllegalStateException("Aucun appareil n'a reçu la notification");
        }
    }

    private static MulticastMessage message(List<String> jetons, String titre, String contenu) {
        return MulticastMessage.builder()
                .addAllTokens(jetons)
                .putData("type", TYPE_MESSAGE)
                .setNotification(Notification.builder().setTitle(titre).setBody(contenu).build())
                .setAndroidConfig(AndroidConfig.builder().setPriority(AndroidConfig.Priority.HIGH)
                        .setNotification(AndroidNotification.builder().setChannelId(CANAL_ANDROID).build()).build())
                .setApnsConfig(ApnsConfig.builder().setAps(Aps.builder().setSound("default").build()).build())
                .build();
    }
}
