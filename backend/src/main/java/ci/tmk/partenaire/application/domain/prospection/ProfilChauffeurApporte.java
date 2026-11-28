package ci.tmk.partenaire.application.domain.prospection;

import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;

/**
 * Chauffeur inscrit par un prospecteur, vu par ce prospecteur (ADR 0024) : son dossier, et une fois le profil créé
 * chez Yango, sa fiche et son véhicule actuel.
 *
 * @param fiche    {@code null} tant que le profil Yango n'est pas créé
 * @param vehicule {@code null} sans véhicule lié
 * @param demande  dernière demande de nouveau véhicule (ADR 0025), ou {@code null}
 */
public record ProfilChauffeurApporte(InscriptionProspect inscription, FicheChauffeur fiche, Vehicule vehicule,
                                     DemandeVehicule demande) {

    public boolean profilCree() {
        return fiche != null && fiche.yangoDriverId() != null;
    }
}
