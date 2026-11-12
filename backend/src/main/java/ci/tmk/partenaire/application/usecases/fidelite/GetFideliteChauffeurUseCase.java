package ci.tmk.partenaire.application.usecases.fidelite;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.fidelite.ClassementNiveau;
import ci.tmk.partenaire.application.domain.fidelite.FideliteChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.MetriquesChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.domain.fidelite.PeriodeEvaluation;
import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.NiveauFideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.PointsRepository;
import ci.tmk.partenaire.application.ports.persistence.PromotionRepository;
import ci.tmk.partenaire.application.ports.persistence.RecompenseRepository;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import org.springframework.transaction.annotation.Transactional;

/** Écran « fidélité » du chauffeur : niveau et progression, points, promotions en cours, parrainage. */
public class GetFideliteChauffeurUseCase {

    private final PolitiqueCreditService politique;
    private final NiveauFideliteRepository niveaux;
    private final FideliteRepository fidelite;
    private final PointsRepository points;
    private final PromotionRepository promotions;
    private final RecompenseRepository recompenses;
    private final ParametresFidelite conf;
    private final Clock horloge;

    public GetFideliteChauffeurUseCase(PolitiqueCreditService politique, NiveauFideliteRepository niveaux,
                                       FideliteRepository fidelite, PointsRepository points,
                                       PromotionRepository promotions, RecompenseRepository recompenses,
                                       ParametresFidelite conf, Clock horloge) {
        this.politique = politique;
        this.niveaux = niveaux;
        this.fidelite = fidelite;
        this.points = points;
        this.promotions = promotions;
        this.recompenses = recompenses;
        this.conf = conf;
        this.horloge = horloge;
    }

    @Transactional(readOnly = true)
    public FideliteChauffeur executer(UUID chauffeurId) {
        FicheChauffeur fiche = politique.chauffeur(chauffeurId);
        LocalDate aujourdhui = LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER));
        List<ParametresNiveau> grille = niveaux.findAll();
        ParametresNiveau suivant = ClassementNiveau.suivant(grille, fiche.niveau());
        int coursesDuMois = mesures(aujourdhui.withDayOfMonth(1), aujourdhui, aujourdhui, chauffeurId)
                .map(MetriquesChauffeur::coursesTerminees).orElse(0);

        List<FideliteChauffeur.PromotionEnCours> enCours = new ArrayList<>();
        for (RegleCampagne regle : promotions.actives()) {
            PeriodeEvaluation periode = PeriodeEvaluation.enCours(regle.periode(), aujourdhui);
            if ((regle.periode().fin() != null && aujourdhui.isAfter(regle.periode().fin()))
                    || aujourdhui.isBefore(regle.periode().debut()) || regle.conditions().isEmpty()) {
                continue;
            }
            var m = mesures(periode.debut(), aujourdhui, aujourdhui, chauffeurId).orElse(null);
            if (m == null || !regle.cible().concerne(m)) {
                continue;
            }
            RegleCampagne.Condition principale = regle.conditions().getFirst();
            enCours.add(new FideliteChauffeur.PromotionEnCours(regle.code(), regle.libelle(),
                    regle.periode().recurrence().name(), principale.metrique().name(),
                    m.valeur(principale.metrique()).longValue(), principale.valeur().longValue(),
                    regle.recompense().valeur().longValue(), regle.recompense().type().name()));
        }
        return new FideliteChauffeur(fiche.niveau(), suivant == null ? null : suivant.code(),
                suivant == null ? null : suivant.seuilCourses(), coursesDuMois, points.solde(chauffeurId),
                conf.pointsParEchange(), conf.valeurEchange(), enCours, recompenses.rechercher(null, chauffeurId, 20),
                GererParrainageUseCase.code(chauffeurId), fidelite.nombreFilleuls(chauffeurId));
    }

    private java.util.Optional<MetriquesChauffeur> mesures(LocalDate debut, LocalDate fin, LocalDate reference,
                                                          UUID chauffeurId) {
        return fidelite.metriques(debut, fin, reference, chauffeurId).stream().findFirst();
    }
}
