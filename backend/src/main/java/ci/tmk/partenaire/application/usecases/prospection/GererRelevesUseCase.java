package ci.tmk.partenaire.application.usecases.prospection;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.comptabilite.Comptes;
import ci.tmk.partenaire.application.domain.comptabilite.LigneEcriture;
import ci.tmk.partenaire.application.domain.comptabilite.PieceComptable;
import ci.tmk.partenaire.application.domain.credit.CanalRemboursement;
import ci.tmk.partenaire.application.domain.prospection.Releve;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ReleveRepository;
import ci.tmk.partenaire.application.services.JournalComptableService;
import org.springframework.transaction.annotation.Transactional;

/** Relevés des prospecteurs : consultation, validation par l'administrateur, paiement (section 6.7). */
public class GererRelevesUseCase {

    private final ReleveRepository releves;
    private final JournalComptableService journal;
    private final AuditRepository audit;
    private final Clock horloge;

    public GererRelevesUseCase(ReleveRepository releves, JournalComptableService journal, AuditRepository audit,
                               Clock horloge) {
        this.releves = releves;
        this.journal = journal;
        this.audit = audit;
        this.horloge = horloge;
    }

    @Transactional(readOnly = true)
    public List<Releve> duMois(String mois) {
        return releves.findByMois(mois);
    }

    @Transactional(readOnly = true)
    public List<Releve> duProspecteur(UUID prospecteurId) {
        return releves.findByProspecteur(prospecteurId, 24);
    }

    @Transactional
    public Releve valider(UUID id, String par) {
        Releve releve = verrouiller(id);
        if (!"CALCULE".equals(releve.statut())) {
            throw new ExceptionMetier("RELEVE_NON_VALIDABLE", "Le relevé est déjà " + releve.statut());
        }
        releves.valider(id, par, horloge.instant());
        audit.tracer(par, "RELEVE_VALIDE", "releve:" + id, null, Map.of("total", releve.total()));
        return releves.findByIdPourMiseAJour(id).orElseThrow();
    }

    /**
     * Paiement d'un relevé validé : écriture 622-PROSPECTION au débit, caisse ou mobile money au crédit.
     * Un relevé négatif (reprises supérieures aux gains) n'est pas payé : il se déduit en dehors de l'application.
     */
    @Transactional
    public Releve payer(UUID id, CanalRemboursement canal, String reference, String par) {
        Releve releve = verrouiller(id);
        if (!"VALIDE".equals(releve.statut())) {
            throw new ExceptionMetier("RELEVE_NON_VALIDE", "Seul un relevé validé peut être payé");
        }
        if (releve.total() <= 0) {
            throw new ExceptionMetier("RELEVE_SANS_MONTANT", "Le relevé ne porte aucun montant à payer");
        }
        if (canal == CanalRemboursement.RETENUE_YANGO) {
            throw new ExceptionMetier("CANAL_INVALIDE", "Canal de paiement invalide");
        }
        String compte = canal == CanalRemboursement.ESPECES ? Comptes.caisse(par)
                : Comptes.mobileMoney(Comptes.OperateurMobileMoney.valueOf(canal.name()));
        journal.enregistrer(new PieceComptable("PAIEMENT_PROSPECTEUR", id.toString(),
                "Commissions " + releve.mois(), par,
                List.of(LigneEcriture.debit(Comptes.PROSPECTION, releve.total()), LigneEcriture.credit(compte, releve.total()))));
        releves.marquerPaye(id, canal.name(), reference, horloge.instant());
        audit.tracer(par, "RELEVE_PAYE", "releve:" + id, null, Map.of("total", releve.total(), "canal", canal));
        return releves.findByIdPourMiseAJour(id).orElseThrow();
    }

    private Releve verrouiller(UUID id) {
        return releves.findByIdPourMiseAJour(id).orElseThrow(() -> new RessourceIntrouvableException("Relevé", id));
    }
}
