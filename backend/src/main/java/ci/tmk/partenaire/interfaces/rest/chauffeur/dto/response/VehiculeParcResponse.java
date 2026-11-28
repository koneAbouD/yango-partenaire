package ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response;

import java.time.Instant;
import java.util.List;

/** Véhicule du parc ; {@code couleur} telle que Yango la donne, {@code conducteurs} les chauffeurs liés. */
public record VehiculeParcResponse(String yangoCarId, String immatriculation, String marque, String modele,
                                   Integer annee, String couleur, String statut, List<String> conducteurs,
                                   Instant majLe) {
}
