package ci.tmk.partenaire.application.usecases.credit;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import org.springframework.transaction.annotation.Transactional;

/** Passage en contentieux décidé par l'administrateur (proposé à J+15). */
public class PasserEnContentieuxUseCase {

    private final AvanceRepository avances;
    private final AuditRepository audit;
    private final Clock horloge;

    public PasserEnContentieuxUseCase(AvanceRepository avances, AuditRepository audit, Clock horloge) {
        this.avances = avances;
        this.audit = audit;
        this.horloge = horloge;
    }

    @Transactional
    public Avance executer(UUID avanceId, String motif, String par) {
        Motifs.exiger(motif);
        Avance avance = avances.findByIdPourMiseAJour(avanceId)
                .orElseThrow(() -> new RessourceIntrouvableException("Avance", avanceId));
        avance.statut().verifierTransition(StatutAvance.CONTENTIEUX);
        avances.mettreAJour(avanceId, Map.of("statut", StatutAvance.CONTENTIEUX.name(),
                "contentieux_le", horloge.instant()));
        audit.tracer(par, "CONTENTIEUX", "avance:" + avanceId, Map.of("statut", avance.statut()),
                Map.of("motif", motif));
        return avances.findById(avanceId).orElseThrow();
    }
}
