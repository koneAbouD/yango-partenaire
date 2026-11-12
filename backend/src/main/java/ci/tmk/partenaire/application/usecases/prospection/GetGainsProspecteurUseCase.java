package ci.tmk.partenaire.application.usecases.prospection;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.prospection.BaremeProspection;
import ci.tmk.partenaire.application.domain.prospection.ChauffeurApporte;
import ci.tmk.partenaire.application.domain.prospection.GainsProspecteur;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.LigneCommission;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.domain.prospection.SuiviChauffeurApporte;
import ci.tmk.partenaire.application.domain.prospection.TypeCommission;
import ci.tmk.partenaire.application.ports.persistence.BaremeRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.persistence.ReleveRepository;
import org.springframework.transaction.annotation.Transactional;

/** Tableau de bord du prospecteur : pipeline, progression vers les primes, palier, estimation, relevés. */
public class GetGainsProspecteurUseCase {

    private final InscriptionRepository inscriptions;
    private final ReleveRepository releves;
    private final BaremeRepository baremes;
    private final CalculerCommissionsUseCase calcul;
    private final Clock horloge;

    public GetGainsProspecteurUseCase(InscriptionRepository inscriptions, ReleveRepository releves,
                                      BaremeRepository baremes, CalculerCommissionsUseCase calcul, Clock horloge) {
        this.inscriptions = inscriptions;
        this.releves = releves;
        this.baremes = baremes;
        this.calcul = calcul;
        this.horloge = horloge;
    }

    @Transactional(readOnly = true)
    public GainsProspecteur executer(UUID prospecteurId) {
        YearMonth mois = YearMonth.now(horloge.withZone(Horaires.FUSEAU_METIER));
        LocalDate aujourdhui = LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER));
        BaremeProspection bareme = baremes.enVigueurA(horloge.instant());
        List<InscriptionProspect> dossiers = inscriptions.findByProspecteur(prospecteurId, 500);
        Map<UUID, ChauffeurApporte> apportes = releves.chauffeursApportes(prospecteurId, mois,
                        Math.max(bareme.delaiActivationJours(), bareme.delaiRetentionJours())).stream()
                .collect(Collectors.toMap(ChauffeurApporte::chauffeurId, Function.identity()));

        List<GainsProspecteur.Progression> pipeline = dossiers.stream().map(i -> {
            ChauffeurApporte c = i.chauffeurId() == null ? null : apportes.get(i.chauffeurId());
            if (c == null) {
                return new GainsProspecteur.Progression(i, 0, bareme.seuilActivationCourses(), 0,
                        bareme.seuilRetentionCourses(), false, false);
            }
            SuiviChauffeurApporte s = SuiviChauffeurApporte.depuis(c, bareme);
            return new GainsProspecteur.Progression(i, courses(c, bareme.delaiActivationJours(), aujourdhui),
                    bareme.seuilActivationCourses(), courses(c, bareme.delaiRetentionJours(), aujourdhui),
                    bareme.seuilRetentionCourses(), s.activationAtteinteLe() != null, s.retentionAtteinteLe() != null);
        }).toList();

        List<LigneCommission> estimation = calcul.simuler(prospecteurId, mois);
        int activationsDuMois = (int) estimation.stream().filter(l -> l.type() == TypeCommission.ACTIVATION).count();
        Integer prochainPalier = bareme.paliers().stream().map(BaremeProspection.Palier::min)
                .filter(min -> min > activationsDuMois && bareme.majoration(min).signum() > 0)
                .min(Integer::compare).orElse(null);
        return new GainsProspecteur(dossiers.size(),
                dossiers.stream().filter(i -> i.statut() == StatutInscription.SOUMISE
                        || i.statut() == StatutInscription.VALIDEE || i.statut() == StatutInscription.CREATION_EN_COURS).count(),
                dossiers.stream().filter(i -> i.statut() == StatutInscription.CREEE).count(),
                pipeline.stream().filter(GainsProspecteur.Progression::active).count(),
                pipeline.stream().filter(GainsProspecteur.Progression::retenu).count(),
                activationsDuMois, bareme.majoration(activationsDuMois), prochainPalier,
                estimation.stream().mapToLong(LigneCommission::montant).sum(),
                releves.findByProspecteur(prospecteurId, 12), pipeline);
    }

    /** Courses terminées dans le délai, à date. */
    private static int courses(ChauffeurApporte c, int delaiJours, LocalDate aujourdhui) {
        return c.coursesParJour().entrySet().stream()
                .filter(e -> e.getKey().isBefore(c.profilCreeLe().plusDays(delaiJours)) && !e.getKey().isAfter(aujourdhui))
                .mapToInt(Map.Entry::getValue).sum();
    }
}
