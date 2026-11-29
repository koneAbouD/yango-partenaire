package ci.tmk.partenaire.application.usecases.chauffeur;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeurYango;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.exception.SaisieManuelleRequiseException;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;

/**
 * Identité d'un chauffeur du parc lue chez Yango (permis, dates), pour préremplir sa modification par la gestion
 * (ADR 0032). Lecture en clair : tracée dans l'audit ({@code IDENTITE_LUE}), sans les valeurs. Appel hors
 * transaction.
 */
public class LireIdentiteChauffeurUseCase {

    private final ChauffeurRepository chauffeurs;
    private final YangoFleetClient yango;
    private final AuditRepository audit;
    private final ExecuteurTransactionnel transaction;

    public LireIdentiteChauffeurUseCase(ChauffeurRepository chauffeurs, YangoFleetClient yango, AuditRepository audit,
                                        ExecuteurTransactionnel transaction) {
        this.chauffeurs = chauffeurs;
        this.yango = yango;
        this.audit = audit;
        this.transaction = transaction;
    }

    public IdentiteChauffeurYango executer(UUID chauffeurId, String par) {
        FicheChauffeur fiche = transaction.executer(() -> chauffeurs.findById(chauffeurId))
                .orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", chauffeurId));
        if (fiche.yangoDriverId() == null) {
            throw new ExceptionMetier("PROFIL_YANGO_ABSENT", "Le profil Yango de ce chauffeur n'est pas encore créé.");
        }
        IdentiteChauffeurYango identite;
        try {
            identite = yango.lireIdentiteChauffeur(fiche.yangoDriverId());
        } catch (SaisieManuelleRequiseException e) {
            throw new ExceptionMetier("IDENTITE_MANUELLE",
                    "Le permis du chauffeur se consulte pour le moment dans le Control room de Yango.");
        } catch (YangoApiException e) {
            throw e.transitoire()
                    ? new ExceptionMetier("YANGO_INDISPONIBLE", "Yango ne répond pas. Réessayez dans quelques minutes.")
                    : new ExceptionMetier("IDENTITE_ILLISIBLE", "Yango n'a pas rendu le profil : " + e.getMessage());
        }
        transaction.executer(() -> {
            audit.tracer(par, "IDENTITE_LUE", "chauffeur:" + chauffeurId, null,
                    Map.of("source", "YANGO", "champs", List.of("telephone", "numeroPermis", "dates")));
            return null;
        });
        return identite;
    }
}
