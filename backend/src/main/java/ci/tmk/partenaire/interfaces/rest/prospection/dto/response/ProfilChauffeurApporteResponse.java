package ci.tmk.partenaire.interfaces.rest.prospection.dto.response;

import java.time.Instant;

import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.DemandeVehiculeResponse;
import ci.tmk.partenaire.interfaces.rest.chauffeur.dto.response.VehiculeResponse;

/**
 * Chauffeur inscrit vu par son prospecteur ; {@code profilCree} faux tant que Yango n'a pas créé le profil.
 * Téléphone masqué (ADR 0026) : {@code modifiable} dit si le prospecteur peut corriger le chauffeur maintenant ;
 * {@code modifiableJusqua}, la fin de son délai une fois le profil créé chez Yango ({@code null} avant, ou une fois
 * passé) ; {@code delaiModificationMinutes}, la durée de ce délai.
 */
public record ProfilChauffeurApporteResponse(InscriptionResponse inscription, boolean profilCree, String niveau,
                                             String workStatusYango, VehiculeResponse vehicule,
                                             DemandeVehiculeResponse demandeVehicule, boolean modifiable,
                                             Instant modifiableJusqua, long delaiModificationMinutes) {
}
