package ci.tmk.partenaire.application.usecases.credit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.credit.EcheanceSuivie;
import ci.tmk.partenaire.application.domain.credit.PalierRelance;
import ci.tmk.partenaire.application.domain.credit.ParametresCredit;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.ports.persistence.EcheanceRepository;
import ci.tmk.partenaire.application.services.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

/**
 * Passage en retard, relances (section 4.4) et contentieux (section 4.3). Pour chaque échéance ouverte, seule
 * la relance du palier atteint le plus élevé est envoyée, une seule fois.
 */
public class SuivreEcheancesUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(SuivreEcheancesUseCase.class);

    private final EcheanceRepository echeances;
    private final AvanceRepository avances;
    private final NotificationService notifications;
    private final ParametresCredit conf;
    private final Clock horloge;

    public SuivreEcheancesUseCase(EcheanceRepository echeances, AvanceRepository avances,
                                  NotificationService notifications, ParametresCredit conf, Clock horloge) {
        this.echeances = echeances;
        this.avances = avances;
        this.notifications = notifications;
        this.conf = conf;
        this.horloge = horloge;
    }

    @Transactional
    public void executer() {
        Instant maintenant = horloge.instant();
        List<UUID> enRetard = echeances.marquerRetards(maintenant);
        if (!enRetard.isEmpty()) {
            avances.marquerEnRetard(enRetard);
        }
        for (EcheanceSuivie e : echeances.ouvertesJusqua(maintenant.plus(Duration.ofHours(24)))) {
            PalierRelance palier = PalierRelance.atteint(e.date(), maintenant, conf.contentieux());
            if (palier != null && echeances.enregistrerRelance(e.echeanceId(), palier)) {
                relancer(e, palier, maintenant);
            }
        }
    }

    private void relancer(EcheanceSuivie e, PalierRelance palier, Instant maintenant) {
        long joursRetard = Math.max(0, Duration.between(e.date(), maintenant).toDays());
        Map<String, Object> variables = new HashMap<>();
        variables.put("montant", e.restant());
        variables.put("date", e.date());
        variables.put("jours", joursRetard);
        variables.put("chauffeur", e.nom());
        variables.put("retenue", e.retenue() && conf.retenue().active() ? " La retenue automatique sur votre solde Yango est active." : "");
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
                avances.marquerContentieuxPropose(e.avanceId());
                notifications.alerter("CONTENTIEUX_PROPOSE", variables, ref, Roles.ADMIN);
            }
            case J_PLUS_30 -> {
                variables.put("motif", "retard de " + joursRetard + " jours");
                if (e.statutAvance() != StatutAvance.CONTENTIEUX && e.statutAvance().peutPasserA(StatutAvance.CONTENTIEUX)) {
                    avances.passerEnContentieux(e.avanceId());
                    notifications.alerter("CONTENTIEUX_AUTOMATIQUE", variables, ref, Roles.ADMIN);
                    LOG.info("Avance {} passée en contentieux ({})", e.avanceId(), variables.get("motif"));
                }
            }
        }
    }
}
