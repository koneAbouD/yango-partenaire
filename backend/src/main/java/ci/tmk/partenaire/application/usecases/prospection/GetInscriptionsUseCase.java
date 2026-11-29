package ci.tmk.partenaire.application.usecases.prospection;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.IdentiteDechiffree;
import ci.tmk.partenaire.application.domain.prospection.InscriptionProspect;
import ci.tmk.partenaire.application.domain.prospection.StatutInscription;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.services.IdentiteService;
import org.springframework.transaction.annotation.Transactional;

public class GetInscriptionsUseCase {

    private final InscriptionRepository inscriptions;
    private final IdentiteService identites;
    private final AuditRepository audit;

    public GetInscriptionsUseCase(InscriptionRepository inscriptions, IdentiteService identites, AuditRepository audit) {
        this.inscriptions = inscriptions;
        this.identites = identites;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public InscriptionProspect parId(UUID id) {
        return inscriptions.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Inscription", id));
    }

    @Transactional(readOnly = true)
    public List<InscriptionProspect> duProspecteur(UUID prospecteurId) {
        return inscriptions.findByProspecteur(prospecteurId, 500);
    }

    /** File de validation et suivi (back-office). */
    @Transactional(readOnly = true)
    public List<InscriptionProspect> rechercher(Set<StatutInscription> statuts, int limite) {
        return inscriptions.rechercher(statuts == null ? Set.of() : statuts, Math.min(Math.max(limite, 1), 500));
    }

    /** Données personnelles en clair, pour le valideur ; chaque consultation est tracée. */
    @Transactional
    public IdentiteDechiffree identite(UUID id, String par) {
        IdentiteDechiffree identite = identites.devoiler(inscriptions.identite(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Inscription", id)));
        audit.tracer(par, "IDENTITE_CONSULTEE", "inscription:" + id, null, Map.of());
        return identite;
    }
}
