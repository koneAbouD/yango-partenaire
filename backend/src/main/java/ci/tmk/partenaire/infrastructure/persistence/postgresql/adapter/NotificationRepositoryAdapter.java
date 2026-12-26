package ci.tmk.partenaire.infrastructure.persistence.postgresql.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.domain.notification.Gabarit;
import ci.tmk.partenaire.application.domain.notification.NotificationAEnvoyer;
import ci.tmk.partenaire.application.domain.notification.NotificationEnvoyee;
import ci.tmk.partenaire.application.ports.persistence.NotificationRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class NotificationRepositoryAdapter implements NotificationRepository {

    private final JdbcClient jdbc;

    NotificationRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Gabarit> gabarit(String code, Canal canal) {
        return jdbc.sql("SELECT titre, texte FROM gabarit_message WHERE code = :code AND canal = :canal")
                .param("code", code).param("canal", canal.name())
                .query((rs, i) -> new Gabarit(rs.getString("titre"), rs.getString("texte"))).optional();
    }

    @Override
    public void inserer(Destinataire destinataire, Canal canal, String gabarit, String titre, String contenu,
                        String reference) {
        boolean backoffice = canal == Canal.BACKOFFICE;
        jdbc.sql("""
                        INSERT INTO notification (id, destinataire_type, destinataire_id, telephone, canal, gabarit,
                            titre, contenu, reference, statut, envoyee_le)
                        VALUES (:id, :type, :destId, :tel, :canal, :gabarit, :titre, :contenu, :ref, :statut,
                            CASE WHEN :backoffice THEN now() END)
                        """)
                .param("id", UUID.randomUUID()).param("type", destinataire.type().name())
                .param("destId", destinataire.id()).param("tel", destinataire.telephone())
                .param("canal", canal.name()).param("gabarit", gabarit).param("titre", titre)
                .param("contenu", contenu).param("ref", reference)
                .param("statut", backoffice ? "ENVOYEE" : "A_ENVOYER").param("backoffice", backoffice)
                .update();
    }

    @Override
    public List<NotificationEnvoyee> alertesNonLues(Set<String> roles, int limite) {
        return jdbc.sql("""
                        SELECT * FROM notification
                         WHERE destinataire_type = 'ROLE' AND destinataire_id IN (:roles) AND canal = 'BACKOFFICE'
                           AND statut <> 'LUE'
                         ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("roles", new ArrayList<>(roles)).param("limite", limite)
                .query(NotificationRepositoryAdapter::lire).list();
    }

    @Override
    public List<NotificationEnvoyee> pushDuChauffeur(UUID chauffeurId, int limite) {
        return jdbc.sql("""
                        SELECT * FROM notification
                         WHERE destinataire_type = 'CHAUFFEUR' AND destinataire_id = :id AND canal = 'PUSH'
                         ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("id", chauffeurId.toString()).param("limite", limite)
                .query(NotificationRepositoryAdapter::lire).list();
    }

    @Override
    public boolean marquerLue(UUID id, String par) {
        return jdbc.sql("UPDATE notification SET statut = 'LUE', lue_le = now(), lue_par = :par WHERE id = :id")
                .param("id", id).param("par", par).update() > 0;
    }

    @Override
    public void enregistrerAppareil(UUID chauffeurId, String jetonPush, String plateforme) {
        // Un seul téléphone par compte (ADR 0042) : l'ancien ne reçoit plus rien.
        jdbc.sql("DELETE FROM appareil WHERE chauffeur_id = :id AND jeton_push <> :jeton")
                .param("id", chauffeurId).param("jeton", jetonPush).update();
        jdbc.sql("""
                        INSERT INTO appareil (jeton_push, chauffeur_id, plateforme) VALUES (:jeton, :chauffeur, :plateforme)
                        ON CONFLICT (jeton_push) DO UPDATE
                           SET chauffeur_id = EXCLUDED.chauffeur_id, plateforme = EXCLUDED.plateforme, maj_le = now()
                        """)
                .param("jeton", jetonPush).param("chauffeur", chauffeurId).param("plateforme", plateforme).update();
    }

    @Override
    public List<String> jetonsPush(UUID chauffeurId) {
        return jdbc.sql("SELECT jeton_push FROM appareil WHERE chauffeur_id = :id").param("id", chauffeurId)
                .query(String.class).list();
    }

    @Override
    public void supprimerAppareil(UUID chauffeurId, String jetonPush) {
        jdbc.sql("DELETE FROM appareil WHERE chauffeur_id = :id AND jeton_push = :jeton")
                .param("id", chauffeurId).param("jeton", jetonPush).update();
    }

    @Override
    public void supprimerAppareils(List<String> jetonsPush) {
        if (jetonsPush.isEmpty()) {
            return;
        }
        jdbc.sql("DELETE FROM appareil WHERE jeton_push IN (:jetons)").param("jetons", jetonsPush).update();
    }

    @Override
    public List<NotificationAEnvoyer> aEnvoyer(Instant maintenant, int limite) {
        return jdbc.sql("""
                        SELECT id, destinataire_type, destinataire_id, telephone, canal, titre, contenu, tentatives
                          FROM notification
                         WHERE statut = 'A_ENVOYER' AND prochaine_tentative_le <= :maintenant
                         ORDER BY cree_le LIMIT :limite
                        """)
                .param("maintenant", Timestamp.from(maintenant)).param("limite", limite)
                .query((rs, i) -> new NotificationAEnvoyer(rs.getObject("id", UUID.class),
                        Destinataire.Type.valueOf(rs.getString("destinataire_type")), rs.getString("destinataire_id"),
                        rs.getString("telephone"), Canal.valueOf(rs.getString("canal")), rs.getString("titre"),
                        rs.getString("contenu"), rs.getInt("tentatives")))
                .list();
    }

    @Override
    public void marquerEnvoyee(UUID id) {
        jdbc.sql("UPDATE notification SET statut = 'ENVOYEE', envoyee_le = now(), tentatives = tentatives + 1 WHERE id = :id")
                .param("id", id).update();
    }

    @Override
    public void reprogrammer(UUID id, boolean abandon, int tentatives, String erreur, Instant prochaine) {
        jdbc.sql("""
                        UPDATE notification
                           SET statut = :statut, tentatives = :tentatives, derniere_erreur = :erreur,
                               prochaine_tentative_le = :prochaine
                         WHERE id = :id
                        """)
                .param("id", id).param("statut", abandon ? "ECHEC" : "A_ENVOYER").param("tentatives", tentatives)
                .param("erreur", erreur).param("prochaine", Timestamp.from(prochaine))
                .update();
    }

    private static NotificationEnvoyee lire(ResultSet rs, int ligne) throws SQLException {
        return new NotificationEnvoyee(rs.getObject("id", UUID.class),
                Destinataire.Type.valueOf(rs.getString("destinataire_type")), rs.getString("destinataire_id"),
                Canal.valueOf(rs.getString("canal")), rs.getString("gabarit"), rs.getString("titre"),
                rs.getString("contenu"), rs.getString("reference"), rs.getString("statut"),
                rs.getTimestamp("cree_le").toInstant());
    }
}
