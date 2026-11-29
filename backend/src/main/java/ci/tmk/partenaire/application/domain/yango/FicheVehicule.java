package ci.tmk.partenaire.application.domain.yango;

import java.util.List;

import ci.tmk.partenaire.application.domain.chauffeur.AffectationVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;

/**
 * Fiche d'un véhicule du parc vue du back-office (ADR 0031).
 *
 * @param chauffeurs chauffeurs liés au véhicule
 * @param historique prises et départs du véhicule, du plus récent au plus ancien
 * @param aJour      {@code true} : lu chez Yango à l'instant ; {@code false} : Yango injoignable (ou mode manuel),
 *                   copie locale du parc, sans boîte de vitesses ni indicatif
 */
public record FicheVehicule(DetailVehiculeYango vehicule, List<FicheChauffeur> chauffeurs,
                            List<AffectationVehicule> historique, boolean aJour) {

    /** Fiche tirée de la seule copie locale. */
    public static FicheVehicule depuisCopie(VehiculeDuParc copie, List<FicheChauffeur> chauffeurs,
                                            List<AffectationVehicule> historique) {
        VehiculeParcYango v = copie.vehicule();
        return new FicheVehicule(new DetailVehiculeYango(v.yangoCarId(), v.immatriculation(), v.marque(), v.modele(),
                v.annee(), null, v.couleur(), null, v.statut(), null), chauffeurs, historique, false);
    }

    /** « Prénom Nom » des chauffeurs liés. */
    public List<String> conducteurs() {
        return chauffeurs.stream().map(FicheChauffeur::nomComplet).toList();
    }
}
