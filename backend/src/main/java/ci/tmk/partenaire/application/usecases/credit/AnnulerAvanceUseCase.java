package ci.tmk.partenaire.application.usecases.credit;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.StatutAvance;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.services.JournalComptableService;
import org.springframework.transaction.annotation.Transactional;

/** Remise de dette : un premier administrateur demande, un second confirme (section 4.2). */
public class AnnulerAvanceUseCase {

    private final AvanceRepository avances;
    private final JournalComptableService journal;
    private final AuditRepository audit;
    private final Clock horloge;

    public AnnulerAvanceUseCase(AvanceRepository avances, JournalComptableService journal, AuditRepository audit,
                                Clock horloge) {
        this.avances = avances;
        this.journal = journal;
        this.audit = audit;
        this.horloge = horloge;
    }

    @Transactional
    public Avance executer(UUID avanceId, String motif, String par) {
        Motifs.exiger(motif);
        Avance avance = avances.findByIdPourMiseAJour(avanceId)
                .orElseThrow(() -> new RessourceIntrouvableException("Avance", avanceId));
        if (!StatutAvance.OUVERTS.contains(avance.statut())) {
            throw new ExceptionMetier("TRANSITION_INTERDITE",
                    "Remise impossible : l'avance n'est pas une dette ouverte (" + avance.statut() + ")");
        }
        if (avance.annulationDemandeePar() == null) {
            avances.mettreAJour(avanceId, Map.of("annulation_demandee_par", par, "annulation_motif", motif));
            audit.tracer(par, "REMISE_DEMANDEE", "avance:" + avanceId, null, Map.of("motif", motif));
            return avances.findById(avanceId).orElseThrow();
        }
        if (avance.annulationDemandeePar().equals(par)) {
            throw new ExceptionMetier("DOUBLE_VALIDATION_REQUISE",
                    "Une remise de dette doit être confirmée par un second administrateur");
        }
        avance.statut().verifierTransition(StatutAvance.ANNULEE);
        long reste = avance.resteDu();
        avances.annulerEcheancesOuvertes(avanceId);
        avances.mettreAJour(avanceId, Map.of("statut", StatutAvance.ANNULEE.name(), "annulee_par", par,
                "annulee_le", horloge.instant()));
        if (reste > 0) {
            journal.enregistrer(new PieceComptable("REMISE_DETTE", avanceId.toString(),
                    "Remise : " + avance.annulationMotif(), par,
                    List.of(LigneEcriture.debit(Comptes.REMISES, reste),
                            LigneEcriture.credit(Comptes.creanceChauffeur(avance.chauffeurId()), reste))));
        }
        audit.tracer(par, "REMISE_CONFIRMEE", "avance:" + avanceId,
                Map.of("demandeePar", avance.annulationDemandeePar()), Map.of("montantRemis", reste));
        return avances.findById(avanceId).orElseThrow();
    }
}
