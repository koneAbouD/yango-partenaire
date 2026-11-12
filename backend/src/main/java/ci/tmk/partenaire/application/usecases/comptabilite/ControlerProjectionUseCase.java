package ci.tmk.partenaire.application.usecases.comptabilite;

import java.util.List;

import ci.tmk.partenaire.application.domain.comptabilite.EcartSolde;
import ci.tmk.partenaire.application.domain.comptabilite.EcartsSoldeDetectes;
import ci.tmk.partenaire.application.ports.event.EvenementPublisher;
import ci.tmk.partenaire.application.services.JournalComptableService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Contrôle nocturne : {@code solde_chauffeur} doit être égal à la somme du journal (section 4.5). */
public class ControlerProjectionUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ControlerProjectionUseCase.class);

    private final JournalComptableService journal;
    private final EvenementPublisher evenements;

    public ControlerProjectionUseCase(JournalComptableService journal, EvenementPublisher evenements) {
        this.journal = journal;
        this.evenements = evenements;
    }

    public List<EcartSolde> executer() {
        List<EcartSolde> ecarts = journal.controlerProjection();
        if (ecarts.isEmpty()) {
            LOG.info("Contrôle solde_chauffeur : aucun écart");
        } else {
            LOG.error("Contrôle solde_chauffeur : {} écart(s) détecté(s) : {}", ecarts.size(), ecarts);
            evenements.publier(new EcartsSoldeDetectes(ecarts));
        }
        return ecarts;
    }
}
