package ci.tmk.partenaire.application.usecases.prospection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.prospection.BaremeProspection;
import ci.tmk.partenaire.application.domain.prospection.CalculCommissions;
import ci.tmk.partenaire.application.domain.prospection.ChauffeurApporte;
import ci.tmk.partenaire.application.domain.prospection.LigneCommission;
import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import ci.tmk.partenaire.application.domain.prospection.Prospecteur;
import ci.tmk.partenaire.application.domain.prospection.Releve;
import ci.tmk.partenaire.application.domain.prospection.SuiviChauffeurApporte;
import ci.tmk.partenaire.application.ports.persistence.BaremeRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.ports.persistence.ReleveRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Calcul mensuel des commissions (section 6.7, le 1er à 03:00) : un relevé par prospecteur. Relancer le
 * calcul d'un mois remplace les relevés encore {@code CALCULE} ; un relevé validé ou payé n'est jamais modifié.
 */
public class CalculerCommissionsUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(CalculerCommissionsUseCase.class);

    private final ProspecteurRepository prospecteurs;
    private final ReleveRepository releves;
    private final BaremeRepository baremes;
    private final NotificationService notifications;
    private final ExecuteurTransactionnel transaction;
    private final ParametresProspection conf;
    private final Clock horloge;

    public CalculerCommissionsUseCase(ProspecteurRepository prospecteurs, ReleveRepository releves,
                                      BaremeRepository baremes, NotificationService notifications,
                                      ExecuteurTransactionnel transaction, ParametresProspection conf, Clock horloge) {
        this.prospecteurs = prospecteurs;
        this.releves = releves;
        this.baremes = baremes;
        this.notifications = notifications;
        this.transaction = transaction;
        this.conf = conf;
        this.horloge = horloge;
    }

    /** Job planifié : le mois écoulé. */
    public List<Releve> moisPrecedent() {
        return executer(YearMonth.now(horloge.withZone(Horaires.FUSEAU_METIER)).minusMonths(1));
    }

    public List<Releve> executer(YearMonth mois) {
        List<Releve> resultat = new ArrayList<>();
        for (UUID prospecteurId : transaction.executer(prospecteurs::avecChauffeursApportes)) {
            Releve releve = transaction.executer(() -> calculer(prospecteurId, mois));
            if (releve != null) {
                resultat.add(releve);
            }
        }
        LOG.info("Commissions de {} : {} relevé(s)", mois, resultat.size());
        return resultat;
    }

    /** Lignes du mois sans rien enregistrer (estimation affichée au prospecteur). */
    public List<LigneCommission> simuler(UUID prospecteurId, YearMonth mois) {
        return transaction.executer(() -> lignes(prospecteurId, mois));
    }

    private Releve calculer(UUID prospecteurId, YearMonth mois) {
        var existant = releves.findByProspecteurEtMois(prospecteurId, mois.toString());
        if (existant.isPresent() && !"CALCULE".equals(existant.get().statut())) {
            return existant.get();
        }
        List<LigneCommission> lignes = lignes(prospecteurId, mois);
        if (lignes.isEmpty() && existant.isEmpty()) {
            return null;
        }
        alerterSiActivationFaible(prospecteurId, mois);
        return releves.remplacer(prospecteurId, mois.toString(), lignes, horloge.instant());
    }

    private List<LigneCommission> lignes(UUID prospecteurId, YearMonth mois) {
        Map<Integer, BaremeProspection> parVersion = baremes.findAll().stream()
                .collect(Collectors.toMap(BaremeProspection::version, Function.identity()));
        BaremeProspection baremeDuMois = baremes.enVigueurA(
                mois.plusMonths(1).atDay(1).atStartOfDay(Horaires.FUSEAU_METIER).toInstant().minusSeconds(1));
        int joursSuivis = parVersion.values().stream()
                .mapToInt(b -> Math.max(b.delaiActivationJours(), b.delaiRetentionJours())).max().orElse(30);
        List<SuiviChauffeurApporte> suivis = releves.chauffeursApportes(prospecteurId, mois, joursSuivis).stream()
                .map(c -> SuiviChauffeurApporte.depuis(c, baremes.enVigueurA(c.inscriptionSoumiseLe())))
                .toList();
        return CalculCommissions.calculer(parVersion, baremeDuMois, mois, suivis, releves.aReprendre(prospecteurId, mois.toString()));
    }

    /** Taux d'activation anormalement bas (section 6.6) parmi les profils dont le délai d'activation est échu. */
    private void alerterSiActivationFaible(UUID prospecteurId, YearMonth mois) {
        BaremeProspection bareme = baremes.enVigueurA(horloge.instant());
        List<ChauffeurApporte> echus = releves.chauffeursApportes(prospecteurId, mois, bareme.delaiActivationJours())
                .stream()
                .filter(c -> !c.fraude()
                        && c.profilCreeLe().plusDays(bareme.delaiActivationJours()).isBefore(mois.atEndOfMonth()))
                .toList();
        if (echus.size() < 10) {
            return;
        }
        long actives = echus.stream().map(c -> SuiviChauffeurApporte.depuis(c, bareme))
                .filter(s -> s.activationAtteinteLe() != null).count();
        BigDecimal taux = BigDecimal.valueOf(actives).divide(BigDecimal.valueOf(echus.size()), 4, RoundingMode.HALF_UP);
        if (taux.compareTo(conf.tauxActivationAlerte()) < 0) {
            String nom = prospecteurs.findById(prospecteurId).map(Prospecteur::nom).orElse(prospecteurId.toString());
            notifications.alerter("ACTIVATION_FAIBLE", Map.of("prospecteur", nom, "motif",
                    actives + " chauffeur(s) activé(s) sur " + echus.size() + " inscrits"), prospecteurId.toString(),
                    Roles.SUPERVISEUR, Roles.ADMIN);
        }
    }
}
