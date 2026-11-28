package ci.tmk.partenaire.application.services;

import java.util.Optional;

import ci.tmk.partenaire.application.domain.yango.Immatriculations;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.ports.persistence.VehiculeParcRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;

/**
 * Retrouve un véhicule du parc par sa plaque, quelle que soit la ponctuation de part et d'autre : {@code AB-123-AB-01},
 * {@code AB 123 AB 01} et {@code AB123AB01} désignent le même véhicule (ADR 0022).
 * <ol>
 *   <li>copie locale du parc ({@code vehicule_parc}, plaque normalisée) ;</li>
 *   <li>sinon Yango ({@code cars/list}), avec les écritures de {@link Immatriculations#variantesRecherche}, jusqu'au
 *   premier véhicule dont la plaque normalisée est la même.</li>
 * </ol>
 * À appeler hors transaction : les appels Yango ne doivent pas en tenir une ouverte.
 */
public class RechercheVehiculeService {

    private final VehiculeParcRepository parc;
    private final YangoFleetClient yango;
    private final ExecuteurTransactionnel transaction;

    public RechercheVehiculeService(VehiculeParcRepository parc, YangoFleetClient yango,
                                    ExecuteurTransactionnel transaction) {
        this.parc = parc;
        this.yango = yango;
        this.transaction = transaction;
    }

    public Optional<VehiculeParcYango> parPlaque(String saisie) {
        String plaque = Immatriculations.normaliser(saisie);
        if (plaque == null) {
            return Optional.empty();
        }
        Optional<VehiculeParcYango> local = transaction.executer(() -> parc.parImmatriculation(plaque));
        if (local.isPresent()) {
            return local;
        }
        for (String texte : Immatriculations.variantesRecherche(saisie)) {
            Optional<VehiculeParcYango> trouve = yango.rechercherVehicules(texte).stream()
                    .filter(v -> Immatriculations.correspondent(v.immatriculation(), plaque))
                    .findFirst();
            if (trouve.isPresent()) {
                return trouve;
            }
        }
        return Optional.empty();
    }
}
