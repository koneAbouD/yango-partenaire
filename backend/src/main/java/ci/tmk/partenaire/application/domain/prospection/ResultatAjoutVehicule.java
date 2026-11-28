package ci.tmk.partenaire.application.domain.prospection;

import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;

/**
 * Issue d'un ajout de véhicule par un prospecteur (ADR 0025) : créé et lié ({@code cree}), ou demande envoyée à la
 * gestion ({@code demande}). Exactement l'un des deux.
 */
public record ResultatAjoutVehicule(VehiculeParcYango cree, DemandeVehicule demande) {

    public boolean enAttente() {
        return demande != null;
    }
}
