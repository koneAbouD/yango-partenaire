package ci.tmk.partenaire.application.usecases.chauffeur;

import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import org.springframework.transaction.annotation.Transactional;

/** Plafond personnalisé ({@code null} = plafond du niveau) et autorisation de retenue (section 4.2). */
public class ModifierParametresCreditUseCase {

    private final ChauffeurRepository chauffeurs;
    private final AuditRepository audit;

    public ModifierParametresCreditUseCase(ChauffeurRepository chauffeurs, AuditRepository audit) {
        this.chauffeurs = chauffeurs;
        this.audit = audit;
    }

    @Transactional
    public FicheChauffeur executer(UUID chauffeurId, Long plafondPersonnalise, boolean retenueAutorisee, String par) {
        if (plafondPersonnalise != null && plafondPersonnalise < 0) {
            throw new ExceptionMetier("PLAFOND_INVALIDE", "Le plafond ne peut pas être négatif");
        }
        FicheChauffeur avant = chauffeurs.findById(chauffeurId)
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", chauffeurId));
        chauffeurs.modifierCredit(chauffeurId, plafondPersonnalise, retenueAutorisee);
        audit.tracer(par, "CHAUFFEUR_CREDIT", "chauffeur:" + chauffeurId,
                Map.of("plafond", String.valueOf(avant.plafondPersonnalise()), "retenue", avant.retenueAutorisee()),
                Map.of("plafond", String.valueOf(plafondPersonnalise), "retenue", retenueAutorisee));
        return chauffeurs.findById(chauffeurId).orElseThrow();
    }
}
