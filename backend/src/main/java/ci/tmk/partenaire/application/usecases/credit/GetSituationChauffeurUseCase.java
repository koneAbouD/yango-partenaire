package ci.tmk.partenaire.application.usecases.credit;

import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.comptabilite.SoldeChauffeur;
import ci.tmk.partenaire.application.domain.credit.Echeance;
import ci.tmk.partenaire.application.domain.credit.RegleCredit;
import ci.tmk.partenaire.application.domain.credit.SituationChauffeur;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.ports.persistence.EcheanceRepository;
import ci.tmk.partenaire.application.ports.persistence.JournalRepository;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import org.springframework.transaction.annotation.Transactional;

/** Situation (section 9) : encours, plafond, crédit disponible, niveau, prochaine échéance, solde Yango. */
public class GetSituationChauffeurUseCase {

    private final PolitiqueCreditService politique;
    private final JournalRepository journal;
    private final EcheanceRepository echeances;

    public GetSituationChauffeurUseCase(PolitiqueCreditService politique, JournalRepository journal,
                                        EcheanceRepository echeances) {
        this.politique = politique;
        this.journal = journal;
        this.echeances = echeances;
    }

    @Transactional(readOnly = true)
    public SituationChauffeur executer(UUID chauffeurId) {
        FicheChauffeur chauffeur = politique.chauffeur(chauffeurId);
        ParametresNiveau niveau = politique.niveau(chauffeur.niveau());
        SoldeChauffeur solde = journal.lireSolde(chauffeurId).orElse(new SoldeChauffeur(chauffeurId, 0, 0));
        long plafond = politique.plafond(chauffeur, niveau);
        Optional<Echeance> prochaine = echeances.prochaineOuverte(chauffeurId);
        return new SituationChauffeur(chauffeurId, chauffeur.nomComplet(), niveau.code(), plafond, solde.encours(),
                solde.enAttente(), RegleCredit.creditDisponible(plafond, solde.encours(), solde.enAttente()),
                prochaine.map(Echeance::dateEcheance).orElse(null), prochaine.map(Echeance::restant).orElse(0L),
                politique.retenueActive(chauffeur), chauffeur.soldeYango(), 0L, politique.motifsBlocage(chauffeur));
    }
}
