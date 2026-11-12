package ci.tmk.partenaire.application.usecases.fidelite;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.common.Horaires;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.domain.fidelite.Recompense;
import ci.tmk.partenaire.application.domain.fidelite.StatutRecompense;
import ci.tmk.partenaire.application.domain.fidelite.TypeRecompense;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.PointsRepository;
import ci.tmk.partenaire.application.ports.persistence.RecompenseRepository;
import ci.tmk.partenaire.application.services.RecompenseService;
import org.springframework.transaction.annotation.Transactional;

/** Échange de points contre du crédit Yango (ex. 500 points = 2 500 FCFA), versé sans validation. */
public class EchangerPointsUseCase {

    private final PointsRepository points;
    private final RecompenseRepository recompenses;
    private final RecompenseService service;
    private final ParametresFidelite conf;
    private final Clock horloge;

    public EchangerPointsUseCase(PointsRepository points, RecompenseRepository recompenses, RecompenseService service,
                                 ParametresFidelite conf, Clock horloge) {
        this.points = points;
        this.recompenses = recompenses;
        this.service = service;
        this.conf = conf;
        this.horloge = horloge;
    }

    @Transactional
    public Recompense executer(UUID chauffeurId, int lots) {
        if (lots < 1 || lots > 100) {
            throw new ExceptionMetier("ECHANGE_INVALIDE", "Nombre de lots attendu entre 1 et 100");
        }
        int cout = lots * conf.pointsParEchange();
        int solde = points.soldeVerrouille(chauffeurId);
        if (solde < cout) {
            throw new ExceptionMetier("POINTS_INSUFFISANTS", "Solde de " + solde + " points, " + cout + " nécessaires");
        }
        long montant = lots * conf.valeurEchange();
        LocalDate aujourdhui = LocalDate.now(horloge.withZone(Horaires.FUSEAU_METIER));
        UUID id = UUID.randomUUID();
        points.enregistrer(chauffeurId, -cout, "Échange contre " + montant + " FCFA", "echange-" + id);
        service.attribuer(new Recompense(id, chauffeurId, null, TypeRecompense.ECHANGE_POINTS, aujourdhui.toString(),
                aujourdhui, aujourdhui, montant, 0, true, StatutRecompense.VALIDEE, null,
                "Échange de " + cout + " points", null, null, null, null, null));
        return recompenses.findById(id).orElseThrow();
    }
}
