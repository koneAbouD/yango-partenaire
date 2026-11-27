package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.domain.notification.Gabarit;
import ci.tmk.partenaire.application.domain.notification.NotificationAEnvoyer;
import ci.tmk.partenaire.application.domain.notification.NotificationEnvoyee;

public interface NotificationRepository {

    Optional<Gabarit> gabarit(String code, Canal canal);

    /** Les alertes du back-office sont enregistrées directement comme envoyées. */
    void inserer(Destinataire destinataire, Canal canal, String gabarit, String titre, String contenu, String reference);

    List<NotificationEnvoyee> alertesNonLues(Set<String> roles, int limite);

    List<NotificationEnvoyee> pushDuChauffeur(UUID chauffeurId, int limite);

    /** @return {@code false} si la notification n'existe pas */
    boolean marquerLue(UUID id, String par);

    void enregistrerAppareil(UUID chauffeurId, String jetonPush, String plateforme);

    List<String> jetonsPush(UUID chauffeurId);

    /** Retire un appareil du chauffeur (déconnexion). */
    void supprimerAppareil(UUID chauffeurId, String jetonPush);

    /** Retire des jetons rejetés définitivement par le fournisseur push (application désinstallée). */
    void supprimerAppareils(List<String> jetonsPush);

    List<NotificationAEnvoyer> aEnvoyer(Instant maintenant, int limite);

    void marquerEnvoyee(UUID id);

    void reprogrammer(UUID id, boolean abandon, int tentatives, String erreur, Instant prochaine);

}
