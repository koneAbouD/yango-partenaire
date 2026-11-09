package ci.tmk.partenaire.notification;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface Notifications {

    /**
     * Met en file une notification par canal, rendue à partir du gabarit {@code code} et des variables. Doit être
     * appelé dans la transaction de l'opération métier : rien n'est envoyé si elle est annulée.
     *
     * @param reference référence métier (ex. id d'avance), pour le suivi
     */
    void envoyer(Destinataire destinataire, String code, Set<Canal> canaux, Map<String, Object> variables,
                 String reference);

    /** Alerte back-office pour un ou plusieurs rôles. */
    default void alerter(String code, Map<String, Object> variables, String reference, String... roles) {
        for (String role : roles) {
            envoyer(Destinataire.role(role), code, Set.of(Canal.BACKOFFICE), variables, reference);
        }
    }

    List<NotificationEnvoyee> alertesNonLues(Set<String> roles, int limite);

    List<NotificationEnvoyee> duChauffeur(UUID chauffeurId, int limite);

    void marquerLue(UUID notificationId, String par);

    void enregistrerAppareil(UUID chauffeurId, String jetonPush, String plateforme);
}
