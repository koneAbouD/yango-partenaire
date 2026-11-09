package ci.tmk.partenaire.credit.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.chauffeur.ChauffeurLicencie;
import ci.tmk.partenaire.commun.securite.Roles;
import ci.tmk.partenaire.credit.StatutAvance;
import ci.tmk.partenaire.notification.Canal;
import ci.tmk.partenaire.notification.Destinataire;
import ci.tmk.partenaire.notification.Notifications;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Passage en retard, relances (section 4.4) et contentieux (section 4.3). Pour chaque échéance ouverte, seule
 * la relance du palier atteint le plus élevé est envoyée, une seule fois (table {@code relance}).
 */
@Component
public class SuiviEcheances {

    private static final Logger LOG = LoggerFactory.getLogger(SuiviEcheances.class);

    enum Palier {
        J_MOINS_1, J, J_PLUS_3, J_PLUS_15, J_PLUS_30
    }

    record EcheanceSuivie(UUID echeanceId, UUID avanceId, UUID chauffeurId, String nom, String telephone,
                          boolean retenue, long restant, Instant date, StatutAvance statutAvance) {
    }

    private final JdbcClient jdbc;
    private final Notifications notifications;
    private final CreditProperties conf;
    private final Clock horloge;

    SuiviEcheances(JdbcClient jdbc, Notifications notifications, CreditProperties conf, Clock horloge) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.conf = conf;
        this.horloge = horloge;
    }

    @Scheduled(cron = "${credit.jobs.suivi-cron:0 */15 * * * *}", zone = "Africa/Abidjan")
    @SchedulerLock(name = "credit-suivi-echeances", lockAtMostFor = "PT14M")
    void planifie() {
        executer();
    }

    @Transactional
    public void executer() {
        Instant maintenant = horloge.instant();
        marquerRetards(maintenant);
        for (EcheanceSuivie e : echeancesOuvertes()) {
            Palier palier = palier(e.date(), maintenant);
            if (palier != null) {
                relancer(e, palier, maintenant);
            }
        }
    }

    /** Palier le plus élevé atteint ; {@code null} si plus de 24 h avant l'échéance. */
    Palier palier(Instant echeance, Instant maintenant) {
        Duration ecart = Duration.between(echeance, maintenant);
        if (ecart.compareTo(Duration.ofDays(conf.contentieux().automatiqueApresJours())) >= 0) {
            return Palier.J_PLUS_30;
        }
        if (ecart.compareTo(Duration.ofDays(conf.contentieux().proposeApresJours())) >= 0) {
            return Palier.J_PLUS_15;
        }
        if (ecart.compareTo(Duration.ofDays(3)) >= 0) {
            return Palier.J_PLUS_3;
        }
        if (!ecart.isNegative()) {
            return Palier.J;
        }
        if (ecart.compareTo(Duration.ofHours(-24)) >= 0) {
            return Palier.J_MOINS_1;
        }
        return null;
    }

    private void marquerRetards(Instant maintenant) {
        List<UUID> avancesEnRetard = jdbc.sql("""
                        UPDATE echeance SET statut = 'EN_RETARD'
                         WHERE statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE') AND date_echeance < :maintenant
                        RETURNING avance_id
                        """)
                .param("maintenant", Timestamp.from(maintenant)).query(UUID.class).list();
        if (!avancesEnRetard.isEmpty()) {
            jdbc.sql("""
                            UPDATE avance SET statut = 'EN_RETARD', maj_le = now()
                             WHERE id IN (:ids) AND statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE')
                            """)
                    .param("ids", avancesEnRetard).update();
        }
    }

    private void relancer(EcheanceSuivie e, Palier palier, Instant maintenant) {
        int nouvelle = jdbc.sql("INSERT INTO relance (echeance_id, type) VALUES (:e, :t) ON CONFLICT DO NOTHING")
                .param("e", e.echeanceId()).param("t", palier.name()).update();
        if (nouvelle == 0) {
            return;
        }
        long joursRetard = Math.max(0, Duration.between(e.date(), maintenant).toDays());
        Map<String, Object> variables = new HashMap<>();
        variables.put("montant", e.restant());
        variables.put("date", e.date());
        variables.put("jours", joursRetard);
        variables.put("chauffeur", e.nom());
        variables.put("retenue", e.retenue() ? " La retenue automatique sur votre solde Yango est active." : "");
        Destinataire chauffeur = Destinataire.chauffeur(e.chauffeurId(), e.telephone());
        String ref = e.avanceId().toString();
        switch (palier) {
            case J_MOINS_1 -> notifications.envoyer(chauffeur, "RELANCE_J_MOINS_1", Set.of(Canal.PUSH, Canal.SMS), variables, ref);
            case J -> notifications.envoyer(chauffeur, "RELANCE_J", Set.of(Canal.PUSH, Canal.WHATSAPP), variables, ref);
            case J_PLUS_3 -> {
                notifications.envoyer(chauffeur, "RELANCE_J_PLUS_3", Set.of(Canal.SMS), variables, ref);
                notifications.alerter("RELANCE_J_PLUS_3", variables, ref, Roles.GESTIONNAIRE);
            }
            case J_PLUS_15 -> {
                jdbc.sql("UPDATE avance SET contentieux_propose_le = now() WHERE id = :id AND contentieux_propose_le IS NULL")
                        .param("id", e.avanceId()).update();
                notifications.alerter("CONTENTIEUX_PROPOSE", variables, ref, Roles.ADMIN);
            }
            case J_PLUS_30 -> {
                variables.put("motif", "retard de " + joursRetard + " jours");
                passerEnContentieux(e.avanceId(), e.statutAvance(), variables);
            }
        }
    }

    private void passerEnContentieux(UUID avanceId, StatutAvance statut, Map<String, Object> variables) {
        if (statut == StatutAvance.CONTENTIEUX || !statut.peutPasserA(StatutAvance.CONTENTIEUX)) {
            return;
        }
        jdbc.sql("UPDATE avance SET statut = 'CONTENTIEUX', contentieux_le = now(), maj_le = now() WHERE id = :id")
                .param("id", avanceId).update();
        notifications.alerter("CONTENTIEUX_AUTOMATIQUE", variables, avanceId.toString(), Roles.ADMIN);
        LOG.info("Avance {} passée en contentieux ({})", avanceId, variables.get("motif"));
    }

    /** Scénario 7 : un chauffeur retiré du parc avec une dette ouverte passe en contentieux. */
    @ApplicationModuleListener
    void surLicenciement(ChauffeurLicencie evenement) {
        List<Map<String, Object>> ouvertes = jdbc.sql("""
                        SELECT a.id, a.statut, c.nom, c.prenom FROM avance a JOIN chauffeur c ON c.id = a.chauffeur_id
                         WHERE a.chauffeur_id = :c AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                         FOR UPDATE OF a
                        """)
                .param("c", evenement.chauffeurId()).query().listOfRows();
        for (Map<String, Object> ligne : ouvertes) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("chauffeur", (ligne.get("prenom") == null ? "" : ligne.get("prenom") + " ") + ligne.get("nom"));
            variables.put("motif", "chauffeur retiré du parc Yango");
            passerEnContentieux((UUID) ligne.get("id"), StatutAvance.valueOf((String) ligne.get("statut")), variables);
        }
    }

    private List<EcheanceSuivie> echeancesOuvertes() {
        return jdbc.sql("""
                        SELECT e.id, e.avance_id, e.montant - e.montant_rembourse AS restant, e.date_echeance,
                               a.chauffeur_id, a.statut AS statut_avance, c.nom, c.prenom, c.telephone, c.retenue_autorisee
                          FROM echeance e
                          JOIN avance a ON a.id = e.avance_id
                          JOIN chauffeur c ON c.id = a.chauffeur_id
                         WHERE e.statut IN ('EN_ATTENTE', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD')
                           AND a.statut IN ('EN_COURS', 'PARTIELLEMENT_REMBOURSEE', 'EN_RETARD', 'CONTENTIEUX')
                           AND e.date_echeance <= :horizon
                        """)
                .param("horizon", Timestamp.from(horloge.instant().plus(Duration.ofHours(24))))
                .query((rs, i) -> new EcheanceSuivie(rs.getObject("id", UUID.class), rs.getObject("avance_id", UUID.class),
                        rs.getObject("chauffeur_id", UUID.class),
                        ((rs.getString("prenom") == null ? "" : rs.getString("prenom") + " ")
                                + (rs.getString("nom") == null ? "" : rs.getString("nom"))).trim(),
                        rs.getString("telephone"), rs.getBoolean("retenue_autorisee"), rs.getLong("restant"),
                        rs.getTimestamp("date_echeance").toInstant(), StatutAvance.valueOf(rs.getString("statut_avance"))))
                .list();
    }
}
