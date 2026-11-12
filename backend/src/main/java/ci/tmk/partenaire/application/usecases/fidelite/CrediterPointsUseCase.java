package ci.tmk.partenaire.application.usecases.fidelite;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.fidelite.CoursesDuJour;
import ci.tmk.partenaire.application.domain.fidelite.EcheancePonctuelle;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.PointsRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Points de fidélité (section 5.1) : par course terminée, multipliés selon le niveau, et par échéance
 * remboursée à l'heure. Idempotent : la référence de chaque mouvement porte le jour ou l'échéance.
 */
public class CrediterPointsUseCase {

    private final FideliteRepository fidelite;
    private final PointsRepository points;
    private final ParametresFidelite conf;
    private final Clock horloge;

    public CrediterPointsUseCase(FideliteRepository fidelite, PointsRepository points, ParametresFidelite conf,
                                 Clock horloge) {
        this.fidelite = fidelite;
        this.points = points;
        this.conf = conf;
        this.horloge = horloge;
    }

    public int jourPrecedent() {
        return executer(LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER)).minusDays(1));
    }

    /** @return nombre de mouvements créés */
    @Transactional
    public int executer(LocalDate jour) {
        int crees = 0;
        for (CoursesDuJour c : fidelite.coursesDuJour(jour)) {
            int gagnes = BigDecimal.valueOf((long) c.courses() * conf.pointsParCourse()).multiply(c.multiplicateur())
                    .setScale(0, RoundingMode.HALF_UP).intValue();
            if (gagnes > 0 && points.enregistrer(c.chauffeurId(), gagnes, c.courses() + " course(s) le " + jour,
                    "courses-" + c.chauffeurId() + "-" + jour)) {
                crees++;
            }
        }
        if (conf.pointsRemboursementALHeure() > 0) {
            for (EcheancePonctuelle e : fidelite.echeancesSoldeesALHeure(jour)) {
                if (points.enregistrer(e.chauffeurId(), conf.pointsRemboursementALHeure(), "Remboursement à l'heure",
                        "echeance-" + e.echeanceId())) {
                    crees++;
                }
            }
        }
        return crees;
    }
}
