package ci.tmk.partenaire.application.usecases.credit;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import org.springframework.transaction.annotation.Transactional;

/** Refus d'une avance : le crédit réservé est libéré et le chauffeur prévenu. */
public class RefuserAvanceUseCase {

    private final AvanceRepository avances;
    private final JournalComptableService journal;
    private final PolitiqueCreditService politique;
    private final AuditRepository audit;
    private final Clock horloge;

    public RefuserAvanceUseCase(AvanceRepository avances, JournalComptableService journal,
                                PolitiqueCreditService politique, AuditRepository audit, Clock horloge) {
        this.avances = avances;
        this.journal = journal;
        this.politique = politique;
        this.audit = audit;
        this.horloge = horloge;
    }

    @Transactional
    public Avance executer(UUID avanceId, String motif, String par) {
        Motifs.exiger(motif);
        Avance avance = avances.findByIdPourMiseAJour(avanceId)
                .orElseThrow(() -> new RessourceIntrouvableException("Avance", avanceId));
        avance.statut().verifierTransition(StatutAvance.REFUSEE);
        avances.mettreAJour(avanceId, Map.of("statut", StatutAvance.REFUSEE.name(), "motif_refus", motif,
                "valide_par", par, "valide_le", horloge.instant()));
        journal.ajusterEnAttente(avance.chauffeurId(), -avance.montant());
        audit.tracer(par, "AVANCE_REFUSEE", "avance:" + avanceId, null, Map.of("motif", motif));
        politique.notifierChauffeur(avance.chauffeurId(), "RECHARGE_REFUSEE",
                Map.of("montant", avance.montant(), "motif", motif), avanceId);
        return avances.findById(avanceId).orElseThrow();
    }
}
