package ci.tmk.partenaire.application.usecases.prospection;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chauffeur frauduleux (faux documents, doublon découvert après coup) : plus aucune prime, et les commissions
 * déjà attribuées seront reprises au relevé suivant (section 6.4, scénario 9).
 */
public class DeclarerFraudeUseCase {

    private final InscriptionRepository inscriptions;
    private final AuditRepository audit;
    private final Clock horloge;

    public DeclarerFraudeUseCase(InscriptionRepository inscriptions, AuditRepository audit, Clock horloge) {
        this.inscriptions = inscriptions;
        this.audit = audit;
        this.horloge = horloge;
    }

    @Transactional
    public InscriptionProspect executer(UUID inscriptionId, String motif, String par) {
        if (motif == null || motif.isBlank()) {
            throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Le motif est obligatoire");
        }
        InscriptionProspect inscription = inscriptions.findByIdPourMiseAJour(inscriptionId)
                .orElseThrow(() -> new RessourceIntrouvableException("Inscription", inscriptionId));
        inscription.statut().verifierTransition(StatutInscription.FRAUDE);
        inscriptions.mettreAJour(inscriptionId, Map.of("statut", StatutInscription.FRAUDE.name(), "motif", motif,
                "traitee_par", par, "traitee_le", horloge.instant()));
        audit.tracer(par, "INSCRIPTION_FRAUDE", "inscription:" + inscriptionId,
                Map.of("statut", inscription.statut()), Map.of("motif", motif));
        return inscriptions.findById(inscriptionId).orElseThrow();
    }
}
