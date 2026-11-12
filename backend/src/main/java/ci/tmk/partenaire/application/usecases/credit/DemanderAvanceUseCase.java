package ci.tmk.partenaire.application.usecases.credit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.common.Roles;
import ci.tmk.partenaire.application.domain.comptabilite.SoldeChauffeur;
import ci.tmk.partenaire.application.domain.credit.Avance;
import ci.tmk.partenaire.application.domain.credit.ParametresCredit;
import ci.tmk.partenaire.application.domain.credit.RegleCredit;
import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import ci.tmk.partenaire.application.services.ValidationAvanceService;
import org.springframework.transaction.annotation.Transactional;

/**
 * Demande d'avance (section 4.1) : crédit disponible calculé sous verrou par chauffeur, validation automatique
 * selon le niveau, sinon mise en file pour les gestionnaires.
 */
public class DemanderAvanceUseCase {

    private final AvanceRepository avances;
    private final PolitiqueCreditService politique;
    private final JournalComptableService journal;
    private final ValidationAvanceService validation;
    private final NotificationService notifications;
    private final AuditRepository audit;
    private final ParametresCredit conf;

    public DemanderAvanceUseCase(AvanceRepository avances, PolitiqueCreditService politique,
                                 JournalComptableService journal, ValidationAvanceService validation,
                                 NotificationService notifications, AuditRepository audit, ParametresCredit conf) {
        this.avances = avances;
        this.politique = politique;
        this.journal = journal;
        this.validation = validation;
        this.notifications = notifications;
        this.audit = audit;
        this.conf = conf;
    }

    /** @param cleIdempotence une même clé renvoie la même avance */
    @Transactional
    public Avance executer(UUID chauffeurId, long montant, String par, String cleIdempotence) {
        Optional<UUID> existante = cleIdempotence == null ? Optional.empty() : avances.findIdByCleIdempotence(cleIdempotence);
        if (existante.isPresent()) {
            return avances.findById(existante.get()).orElseThrow();
        }
        if (montant <= 0) {
            throw new ExceptionMetier("MONTANT_INVALIDE", "Le montant doit être strictement positif");
        }
        FicheChauffeur chauffeur = politique.chauffeur(chauffeurId);
        ParametresNiveau niveau = politique.niveau(chauffeur.niveau());

        // Verrou par chauffeur : deux demandes simultanées ne peuvent pas dépasser le plafond (scénario 2).
        SoldeChauffeur solde = journal.verrouillerSolde(chauffeurId);
        List<String> blocages = politique.motifsBlocage(chauffeur);
        if (!blocages.isEmpty()) {
            throw new ExceptionMetier("AVANCE_BLOQUEE", "Nouvelle avance impossible : " + String.join(" ; ", blocages));
        }
        long plafond = politique.plafond(chauffeur, niveau);
        long disponible = RegleCredit.creditDisponible(plafond, solde.encours(), solde.enAttente());
        if (montant > disponible) {
            throw new ExceptionMetier("CREDIT_INSUFFISANT",
                    "Crédit disponible : " + disponible + " FCFA (plafond " + plafond + " FCFA)");
        }

        UUID id = UUID.randomUUID();
        avances.inserer(id, chauffeurId, montant, niveau.code(), par, cleIdempotence);
        journal.ajusterEnAttente(chauffeurId, montant);
        audit.tracer(par, "AVANCE_DEMANDEE", "avance:" + id, null, Map.of("montant", montant, "chauffeur", chauffeurId));

        if (niveau.validationAuto() && montant <= conf.seuilValidationAuto()) {
            return validation.validerEtRecharger(avances.findByIdPourMiseAJour(id).orElseThrow(), chauffeur, Roles.SYSTEME);
        }
        notifications.alerter("AVANCE_A_VALIDER", Map.of("chauffeur", chauffeur.nomComplet(), "montant", montant),
                id.toString(), Roles.GESTIONNAIRE);
        return avances.findById(id).orElseThrow();
    }
}
