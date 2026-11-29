package ci.tmk.partenaire.interfaces.rest.chauffeur.mapper;

import ci.tmk.partenaire.application.domain.prospection.DemandeVehicule;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.DemandeVehiculeResponse;

public final class DemandeVehiculeRestMapper {

    private DemandeVehiculeRestMapper() {
    }

    public static DemandeVehiculeResponse versReponse(DemandeVehicule d) {
        if (d == null) {
            return null;
        }
        var v = d.vehicule();
        return new DemandeVehiculeResponse(d.id(), d.inscriptionId(), v.immatriculation(), v.marque(), v.modele(),
                v.annee(), v.couleur().name(), v.boite().name(), d.statut().name(), d.motif(), d.chauffeurNom(),
                d.prospecteurNom(), d.creeLe(), d.decideLe());
    }
}
