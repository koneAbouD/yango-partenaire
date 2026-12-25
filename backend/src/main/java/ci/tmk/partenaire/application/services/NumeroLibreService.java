package ci.tmk.partenaire.application.services;

import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.StatutChauffeur;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;

/**
 * Conditions d'un changement de numéro (ADR 0037), vérifiées à la demande puis de nouveau à l'acceptation : jusqu'à
 * 24 h les séparent, pendant lesquelles le numéro a pu être attribué ou le chauffeur bloqué.
 */
public class NumeroLibreService {

    private final ChauffeurRepository chauffeurs;
    private final InscriptionRepository inscriptions;
    private final ProspecteurRepository prospecteurs;
    private final IdentiteService identites;

    public NumeroLibreService(ChauffeurRepository chauffeurs, InscriptionRepository inscriptions,
                              ProspecteurRepository prospecteurs, IdentiteService identites) {
        this.chauffeurs = chauffeurs;
        this.inscriptions = inscriptions;
        this.prospecteurs = prospecteurs;
        this.identites = identites;
    }

    public void verifierChauffeur(FicheChauffeur c) {
        if (c.yangoDriverId() == null || c.licencie() || c.statut() != StatutChauffeur.ACTIF) {
            throw new ExceptionMetier("CHAUFFEUR_INACTIF",
                    "Le numéro d'un chauffeur bloqué ou absent du parc Yango ne peut pas être changé.");
        }
    }

    public void verifierNumero(UUID chauffeurId, String nouveau) {
        UUID dossier = inscriptions.findByChauffeur(chauffeurId).map(i -> i.id()).orElse(null);
        if (chauffeurs.autreChauffeurAvec(nouveau, null, chauffeurId).isPresent()
                || inscriptions.autreDossierVivant(identites.empreinteTelephone(nouveau), null, dossier).isPresent()
                || prospecteurs.findByTelephone(nouveau).isPresent()) {
            throw dejaUtilise();
        }
    }

    public static ExceptionMetier dejaUtilise() {
        return new ExceptionMetier("NUMERO_DEJA_UTILISE", "Ce numéro est déjà utilisé.");
    }
}
