package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.auth.DecideurConnexion;
import ci.tmk.partenaire.application.domain.auth.DemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.StatutDemandeConnexion;
import ci.tmk.partenaire.application.domain.auth.Valideur;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;

/**
 * Le valideur accepte ou refuse une connexion sur un nouveau téléphone (ADR 0017) : le prospecteur désigné pour les
 * demandes qui lui reviennent, la gestion pour toutes (elle reprend la main si un prospecteur ne répond pas). Un code
 * oublié n'est montré qu'aux administrateurs, seuls à en décider (ADR 0041).
 */
public class ValiderConnexionUseCase {

    private final ValidationConnexionRepository validations;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public ValiderConnexionUseCase(ValidationConnexionRepository validations, AuditRepository audit,
                                   ExecuteurTransactionnel transaction, Clock horloge) {
        this.validations = validations;
        this.audit = audit;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public List<DemandeConnexion> enAttente(DecideurConnexion decideur) {
        Instant maintenant = horloge.instant();
        return transaction.executer(() -> decideur.prospecteurId() == null
                ? validations.enAttentePourGestion(maintenant).stream()
                        .filter(d -> decideur.admin() || !d.codeOublie()).toList()
                : validations.enAttentePourProspecteur(decideur.prospecteurId(), maintenant));
    }

    public void decider(UUID demandeId, boolean accepter, DecideurConnexion decideur) {
        Instant maintenant = horloge.instant();
        transaction.executer(() -> {
            DemandeConnexion d = validations.parIdVerrouille(demandeId)
                    .orElseThrow(() -> new RessourceIntrouvableException("Demande de connexion", demandeId));
            boolean autorise = decideur.prospecteurId() == null
                    || (d.valideur().type() == Valideur.Type.PROSPECTEUR
                    && decideur.prospecteurId().equals(d.valideur().prospecteurId()));
            if (!autorise || (d.codeOublie() && !decideur.admin())) {
                throw new RessourceIntrouvableException("Demande de connexion", demandeId);
            }
            if (!d.ouverte(maintenant)) {
                throw new ExceptionMetier("DEMANDE_CLOSE",
                        d.expiree(maintenant) ? "Cette demande a expiré." : "Cette demande a déjà été traitée.");
            }
            StatutDemandeConnexion statut = accepter ? StatutDemandeConnexion.ACCEPTEE : StatutDemandeConnexion.REFUSEE;
            validations.changerStatut(d.id(), statut, maintenant, decideur.identifiant());
            audit.tracer(decideur.identifiant(), accepter ? "CONNEXION_ACCEPTEE" : "CONNEXION_REFUSEE",
                    "demande_connexion:" + d.id(), null,
                    Map.of("telephone", d.telephone(), "appareil", d.appareilId(), "motif", d.motif().name()));
        });
    }
}
