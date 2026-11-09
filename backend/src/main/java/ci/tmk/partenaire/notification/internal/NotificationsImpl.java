package ci.tmk.partenaire.notification.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ci.tmk.partenaire.commun.HorlogeConfig;
import ci.tmk.partenaire.commun.RessourceIntrouvableException;
import ci.tmk.partenaire.notification.Canal;
import ci.tmk.partenaire.notification.Destinataire;
import ci.tmk.partenaire.notification.NotificationEnvoyee;
import ci.tmk.partenaire.notification.Notifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NotificationsImpl implements Notifications {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationsImpl.class);
    private static final Pattern VARIABLE = Pattern.compile("\\{([a-zA-Z]+)}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH'h'mm", Locale.FRANCE)
            .withZone(HorlogeConfig.FUSEAU_METIER);

    private record Gabarit(String titre, String texte) {
    }

    private final JdbcClient jdbc;
    private final NotificationProperties proprietes;

    NotificationsImpl(JdbcClient jdbc, NotificationProperties proprietes) {
        this.jdbc = jdbc;
        this.proprietes = proprietes;
    }

    @Override
    @Transactional
    public void envoyer(Destinataire destinataire, String code, Set<Canal> canaux, Map<String, Object> variables,
                        String reference) {
        Map<String, Object> valeurs = new java.util.HashMap<>(variables);
        valeurs.putIfAbsent("lien", proprietes.lienPaiement());
        for (Canal canal : canaux) {
            Optional<Gabarit> gabarit = jdbc.sql("SELECT titre, texte FROM gabarit_message WHERE code = :code AND canal = :canal")
                    .param("code", code).param("canal", canal.name())
                    .query((rs, i) -> new Gabarit(rs.getString("titre"), rs.getString("texte"))).optional();
            if (gabarit.isEmpty()) {
                LOG.warn("Gabarit {} absent pour le canal {} : notification ignorée", code, canal);
                continue;
            }
            boolean backoffice = canal == Canal.BACKOFFICE;
            jdbc.sql("""
                            INSERT INTO notification (id, destinataire_type, destinataire_id, telephone, canal, gabarit,
                                titre, contenu, reference, statut, envoyee_le)
                            VALUES (:id, :type, :destId, :tel, :canal, :gabarit, :titre, :contenu, :ref, :statut,
                                CASE WHEN :backoffice THEN now() END)
                            """)
                    .param("id", UUID.randomUUID())
                    .param("type", destinataire.type().name())
                    .param("destId", destinataire.id())
                    .param("tel", destinataire.telephone())
                    .param("canal", canal.name())
                    .param("gabarit", code)
                    .param("titre", rendre(gabarit.get().titre(), valeurs))
                    .param("contenu", rendre(gabarit.get().texte(), valeurs))
                    .param("ref", reference)
                    .param("statut", backoffice ? "ENVOYEE" : "A_ENVOYER")
                    .param("backoffice", backoffice)
                    .update();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationEnvoyee> alertesNonLues(Set<String> roles, int limite) {
        if (roles.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        SELECT * FROM notification
                         WHERE destinataire_type = 'ROLE' AND destinataire_id IN (:roles) AND canal = 'BACKOFFICE'
                           AND statut <> 'LUE'
                         ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("roles", new ArrayList<>(roles)).param("limite", limite)
                .query(NotificationsImpl::lire).list();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationEnvoyee> duChauffeur(UUID chauffeurId, int limite) {
        return jdbc.sql("""
                        SELECT * FROM notification
                         WHERE destinataire_type = 'CHAUFFEUR' AND destinataire_id = :id AND canal = 'PUSH'
                         ORDER BY cree_le DESC LIMIT :limite
                        """)
                .param("id", chauffeurId.toString()).param("limite", limite)
                .query(NotificationsImpl::lire).list();
    }

    @Override
    @Transactional
    public void marquerLue(UUID notificationId, String par) {
        int lignes = jdbc.sql("UPDATE notification SET statut = 'LUE', lue_le = now(), lue_par = :par WHERE id = :id")
                .param("id", notificationId).param("par", par).update();
        if (lignes == 0) {
            throw new RessourceIntrouvableException("Notification", notificationId);
        }
    }

    @Override
    @Transactional
    public void enregistrerAppareil(UUID chauffeurId, String jetonPush, String plateforme) {
        jdbc.sql("""
                        INSERT INTO appareil (jeton_push, chauffeur_id, plateforme) VALUES (:jeton, :chauffeur, :plateforme)
                        ON CONFLICT (jeton_push) DO UPDATE
                           SET chauffeur_id = EXCLUDED.chauffeur_id, plateforme = EXCLUDED.plateforme, maj_le = now()
                        """)
                .param("jeton", jetonPush).param("chauffeur", chauffeurId).param("plateforme", plateforme).update();
    }

    /** Remplace {@code {variable}} ; montants au format « 5 000 », dates en heure d'Abidjan. */
    static String rendre(String gabarit, Map<String, Object> variables) {
        Matcher m = VARIABLE.matcher(gabarit);
        StringBuilder sortie = new StringBuilder();
        while (m.find()) {
            Object valeur = variables.get(m.group(1));
            m.appendReplacement(sortie, Matcher.quoteReplacement(formater(valeur)));
        }
        m.appendTail(sortie);
        return sortie.toString();
    }

    private static String formater(Object valeur) {
        if (valeur == null) {
            return "";
        }
        if (valeur instanceof Long || valeur instanceof Integer) {
            return NumberFormat.getIntegerInstance(Locale.FRANCE).format(valeur).replace(' ', ' ').replace(' ', ' ');
        }
        if (valeur instanceof Instant || valeur instanceof TemporalAccessor) {
            return DATE.format((TemporalAccessor) valeur);
        }
        return valeur.toString();
    }

    private static NotificationEnvoyee lire(ResultSet rs, int ligne) throws SQLException {
        return new NotificationEnvoyee(rs.getObject("id", UUID.class),
                Destinataire.Type.valueOf(rs.getString("destinataire_type")), rs.getString("destinataire_id"),
                Canal.valueOf(rs.getString("canal")), rs.getString("gabarit"), rs.getString("titre"),
                rs.getString("contenu"), rs.getString("reference"), rs.getString("statut"),
                rs.getTimestamp("cree_le").toInstant());
    }
}
