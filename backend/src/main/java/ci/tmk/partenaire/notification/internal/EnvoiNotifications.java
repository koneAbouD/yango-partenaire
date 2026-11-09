package ci.tmk.partenaire.notification.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import ci.tmk.partenaire.notification.Canal;
import ci.tmk.partenaire.notification.EnvoyeurCanal;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Job d'envoi : chaque notification est retentée selon {@code notification.delais-tentatives}. */
@Component
public class EnvoiNotifications {

    private static final Logger LOG = LoggerFactory.getLogger(EnvoiNotifications.class);

    private record AEnvoyer(UUID id, String destinataireType, String destinataireId, String telephone, Canal canal,
                            String titre, String contenu, int tentatives) {
    }

    private final JdbcClient jdbc;
    private final Map<Canal, EnvoyeurCanal> envoyeurs;
    private final NotificationProperties proprietes;
    private final Clock horloge;

    EnvoiNotifications(JdbcClient jdbc, List<EnvoyeurCanal> envoyeurs, NotificationProperties proprietes,
                       Clock horloge) {
        this.jdbc = jdbc;
        this.envoyeurs = envoyeurs.stream().collect(Collectors.toMap(EnvoyeurCanal::canal, Function.identity(),
                (a, b) -> b));
        this.proprietes = proprietes;
        this.horloge = horloge;
    }

    @Scheduled(fixedDelayString = "${notification.jobs.envoi-intervalle:PT15S}")
    @SchedulerLock(name = "envoi-notifications", lockAtMostFor = "PT5M")
    public int envoyer() {
        List<AEnvoyer> lot = jdbc.sql("""
                        SELECT id, destinataire_type, destinataire_id, telephone, canal, titre, contenu, tentatives
                          FROM notification
                         WHERE statut = 'A_ENVOYER' AND prochaine_tentative_le <= :maintenant
                         ORDER BY cree_le LIMIT :limite
                        """)
                .param("maintenant", Timestamp.from(horloge.instant()))
                .param("limite", proprietes.tailleLot())
                .query((rs, i) -> new AEnvoyer(rs.getObject("id", UUID.class), rs.getString("destinataire_type"),
                        rs.getString("destinataire_id"), rs.getString("telephone"), Canal.valueOf(rs.getString("canal")),
                        rs.getString("titre"), rs.getString("contenu"), rs.getInt("tentatives")))
                .list();
        lot.forEach(this::envoyer);
        return lot.size();
    }

    private void envoyer(AEnvoyer n) {
        EnvoyeurCanal envoyeur = envoyeurs.get(n.canal());
        try {
            if (envoyeur == null) {
                throw new IllegalStateException("Aucun fournisseur pour le canal " + n.canal());
            }
            List<String> jetons = n.canal() == Canal.PUSH && "CHAUFFEUR".equals(n.destinataireType())
                    ? jdbc.sql("SELECT jeton_push FROM appareil WHERE chauffeur_id = :id")
                    .param("id", UUID.fromString(n.destinataireId())).query(String.class).list()
                    : List.of();
            envoyeur.envoyer(n.telephone(), jetons, n.titre(), n.contenu());
            jdbc.sql("UPDATE notification SET statut = 'ENVOYEE', envoyee_le = now(), tentatives = tentatives + 1 WHERE id = :id")
                    .param("id", n.id()).update();
        } catch (RuntimeException e) {
            int tentatives = n.tentatives() + 1;
            List<Duration> delais = proprietes.delaisTentatives();
            boolean abandon = tentatives > delais.size();
            LOG.warn("Notification {} ({}) non envoyée, tentative {} : {}", n.id(), n.canal(), tentatives, e.getMessage());
            jdbc.sql("""
                            UPDATE notification
                               SET statut = :statut, tentatives = :tentatives, derniere_erreur = :erreur,
                                   prochaine_tentative_le = :prochaine
                             WHERE id = :id
                            """)
                    .param("id", n.id())
                    .param("statut", abandon ? "ECHEC" : "A_ENVOYER")
                    .param("tentatives", tentatives)
                    .param("erreur", e.getMessage())
                    .param("prochaine", Timestamp.from(horloge.instant()
                            .plus(delais.get(Math.min(tentatives - 1, delais.size() - 1)))))
                    .update();
        }
    }
}
