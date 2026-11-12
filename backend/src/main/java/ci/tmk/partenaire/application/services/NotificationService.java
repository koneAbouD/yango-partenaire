package ci.tmk.partenaire.application.services;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.domain.notification.Gabarit;
import ci.tmk.partenaire.application.ports.persistence.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Met en file les notifications rendues depuis les gabarits paramétrables. Appelé dans la transaction de
 * l'opération métier : rien n'est envoyé si elle est annulée.
 */
public class NotificationService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final String lienPaiement;

    public NotificationService(NotificationRepository notifications, String lienPaiement) {
        this.notifications = notifications;
        this.lienPaiement = lienPaiement;
    }

    /** Une notification par canal, rendue à partir du gabarit {@code code}. */
    public void envoyer(Destinataire destinataire, String code, Set<Canal> canaux, Map<String, Object> variables,
                        String reference) {
        Map<String, Object> valeurs = new HashMap<>(variables);
        valeurs.putIfAbsent("lien", lienPaiement);
        for (Canal canal : canaux) {
            Optional<Gabarit> gabarit = notifications.gabarit(code, canal);
            if (gabarit.isEmpty()) {
                LOG.warn("Gabarit {} absent pour le canal {} : notification ignorée", code, canal);
                continue;
            }
            notifications.inserer(destinataire, canal, code, Gabarit.rendre(gabarit.get().titre(), valeurs),
                    Gabarit.rendre(gabarit.get().texte(), valeurs), reference);
        }
    }

    /** Alerte back-office pour un ou plusieurs rôles. */
    public void alerter(String code, Map<String, Object> variables, String reference, String... roles) {
        for (String role : roles) {
            envoyer(Destinataire.role(role), code, Set.of(Canal.BACKOFFICE), variables, reference);
        }
    }
}
