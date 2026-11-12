package ci.tmk.partenaire.application.domain.notification;

import java.util.UUID;

/** Notification en file d'envoi. */
public record NotificationAEnvoyer(UUID id, Destinataire.Type destinataireType, String destinataireId,
                                   String telephone, Canal canal, String titre, String contenu, int tentatives) {
}
