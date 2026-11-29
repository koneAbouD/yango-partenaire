package ci.tmk.partenaire.application.domain.yango;

import java.util.List;

/**
 * Fiche d'un véhicule du parc vue du back-office (ADR 0031).
 *
 * @param conducteurs chauffeurs liés, « Prénom Nom »
 * @param aJour       {@code true} : lu chez Yango à l'instant ; {@code false} : Yango injoignable (ou mode manuel),
 *                    copie locale du parc, sans boîte de vitesses ni indicatif
 */
public record FicheVehicule(DetailVehiculeYango vehicule, List<String> conducteurs, boolean aJour) {

    /** Fiche tirée de la seule copie locale. */
    public static FicheVehicule depuisCopie(VehiculeDuParc copie) {
        VehiculeParcYango v = copie.vehicule();
        return new FicheVehicule(new DetailVehiculeYango(v.yangoCarId(), v.immatriculation(), v.marque(), v.modele(),
                v.annee(), null, v.couleur(), null, v.statut(), null), copie.conducteurs(), false);
    }
}
