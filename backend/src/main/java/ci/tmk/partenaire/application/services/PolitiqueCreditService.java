package ci.tmk.partenaire.application.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.StatutChauffeur;
import ci.tmk.partenaire.application.domain.credit.ParametresCredit;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.ports.persistence.ChangementNumeroRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.EcheanceRepository;
import ci.tmk.partenaire.application.ports.persistence.NiveauFideliteRepository;

/** Règles transverses du crédit : plafond, blocages (section 4.2), accès aux fiches et notifications. */
public class PolitiqueCreditService {

    private static final DateTimeFormatter REPRISE = DateTimeFormatter.ofPattern("dd/MM 'à' HH'h'mm")
            .withZone(Horaires.FUSEAU_METIER);

    private final ChauffeurRepository chauffeurs;
    private final NiveauFideliteRepository niveaux;
    private final EcheanceRepository echeances;
    private final AvanceRepository avances;
    private final NotificationService notifications;
    private final ParametresCredit conf;
    private final Clock horloge;
    private final ChangementNumeroRepository changementsNumero;
    private final Duration blocageApresChangementNumero;

    public PolitiqueCreditService(ChauffeurRepository chauffeurs, NiveauFideliteRepository niveaux,
                                  EcheanceRepository echeances, AvanceRepository avances,
                                  NotificationService notifications, ParametresCredit conf, Clock horloge,
                                  ChangementNumeroRepository changementsNumero,
                                  Duration blocageApresChangementNumero) {
        this.chauffeurs = chauffeurs;
        this.niveaux = niveaux;
        this.echeances = echeances;
        this.avances = avances;
        this.notifications = notifications;
        this.conf = conf;
        this.horloge = horloge;
        this.changementsNumero = changementsNumero;
        this.blocageApresChangementNumero = blocageApresChangementNumero;
    }

    public FicheChauffeur chauffeur(UUID chauffeurId) {
        return chauffeurs.findById(chauffeurId)
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", chauffeurId));
    }

    public ParametresNiveau niveau(String code) {
        return niveaux.findByCode(code)
                .orElseThrow(() -> new RessourceIntrouvableException("Niveau de fidélité", code));
    }

    /** Retenue automatique effective : en service (ADR 0036) et autorisée par la convention du chauffeur. */
    public boolean retenueActive(FicheChauffeur chauffeur) {
        return conf.retenue().active() && chauffeur.retenueAutorisee();
    }

    /** Plafond personnalisé, sinon celui du niveau. */
    public long plafond(FicheChauffeur chauffeur, ParametresNiveau niveau) {
        return chauffeur.plafondPersonnalise() != null ? chauffeur.plafondPersonnalise() : niveau.plafondCredit();
    }

    /** Blocages automatiques d'une nouvelle avance, hors plafond ; liste vide = avance possible. */
    public List<String> motifsBlocage(FicheChauffeur chauffeur) {
        List<String> motifs = new ArrayList<>();
        Instant maintenant = horloge.instant();
        if (chauffeur.statut() == StatutChauffeur.BLOQUE) {
            motifs.add("compte bloqué par le partenaire");
        }
        if (chauffeur.yangoDriverId() == null) {
            motifs.add("profil Yango absent");
        }
        if (chauffeur.licencie()) {
            motifs.add("chauffeur retiré du parc Yango");
        }
        if ("not_working".equals(chauffeur.workStatusYango()) && chauffeur.workStatusDepuis() != null
                && chauffeur.workStatusDepuis().isBefore(maintenant.minus(Duration.ofDays(conf.joursInactiviteBlocage())))) {
            motifs.add("inactif chez Yango depuis plus de " + conf.joursInactiviteBlocage() + " jours");
        }
        Optional<Instant> plusAncienne = echeances.plusAncienneOuverte(chauffeur.id());
        if (plusAncienne.isPresent()
                && plusAncienne.get().isBefore(maintenant.minus(Duration.ofDays(conf.joursRetardBlocage())))) {
            motifs.add("échéance en retard de plus de " + conf.joursRetardBlocage() + " jours");
        }
        if (avances.aDetteEnContentieux(chauffeur.id())) {
            motifs.add("dette en contentieux");
        }
        // Compte peut-être détourné : un délai laisse au chauffeur le temps de se manifester (ADR 0037).
        changementsNumero.dernierChangement(chauffeur.id()).map(le -> le.plus(blocageApresChangementNumero))
                .filter(maintenant::isBefore)
                .ifPresent(fin -> motifs.add("numéro changé récemment, recharges possibles à partir du "
                        + REPRISE.format(fin)));
        return motifs;
    }

    /** Notification push au chauffeur (dans la transaction appelante). */
    public void notifierChauffeur(UUID chauffeurId, String gabarit, Map<String, Object> variables, UUID reference) {
        FicheChauffeur chauffeur = chauffeur(chauffeurId);
        notifications.envoyer(Destinataire.chauffeur(chauffeurId, chauffeur.telephone()), gabarit, Set.of(Canal.PUSH),
                variables, reference.toString());
    }
}
