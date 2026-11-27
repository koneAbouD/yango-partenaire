package ci.tmk.partenaire.application.domain.chauffeur;

import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;

/**
 * Peut-on lier ce véhicule du parc à ce chauffeur (ADR 0016) ? Seul un véhicule sans chauffeur ou à l'arrêt
 * ({@code no_driver}, {@code not_working}) se prend ; jamais un véhicule qu'un autre chauffeur conduit, ni un
 * véhicule au garage ou en cours de traitement chez Yango.
 */
public final class RegleChangementVehicule {

    private RegleChangementVehicule() {
    }

    /** Refus motivé : {@code code} pour l'API, {@code message} pour le chauffeur. */
    public record Refus(String code, String message) {
    }

    /**
     * @param actuel        véhicule courant du chauffeur, s'il en a un
     * @param conducteurDe  chauffeur auquel le véhicule demandé est lié dans la base, s'il l'est
     */
    public static Optional<Refus> refus(UUID chauffeurId, Vehicule actuel, VehiculeParcYango demande,
                                        Optional<UUID> conducteurDe) {
        if (actuel != null && actuel.yangoCarId().equals(demande.yangoCarId())) {
            return Optional.of(new Refus("DEJA_VOTRE_VEHICULE", "Ce véhicule est déjà le vôtre."));
        }
        if (conducteurDe.isPresent() && !conducteurDe.get().equals(chauffeurId)) {
            return Optional.of(new Refus("VEHICULE_DEJA_PRIS", "Ce véhicule est déjà conduit par un autre chauffeur."));
        }
        String statut = demande.statut() == null ? "unknown" : demande.statut();
        return switch (statut) {
            case "no_driver", "not_working" -> Optional.empty();
            case "working" -> Optional.of(new Refus("VEHICULE_DEJA_PRIS",
                    "Ce véhicule est déjà conduit par un autre chauffeur."));
            case "repairing" -> Optional.of(new Refus("VEHICULE_INDISPONIBLE", "Ce véhicule est en réparation."));
            default -> Optional.of(new Refus("VEHICULE_INDISPONIBLE",
                    "Ce véhicule n'est pas disponible pour le moment. Contactez votre gestionnaire."));
        };
    }
}
