package ci.tmk.partenaire.application.ports.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ci.tmk.partenaire.application.domain.yango.VehiculeDuParc;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;

/** Copie locale des véhicules du parc Yango (ADR 0021). */
public interface VehiculeParcRepository {

    /** Insère ou met à jour les véhicules lus, marqués vus à {@code vuLe}. */
    void enregistrer(List<VehiculeParcYango> vehicules, Instant vuLe);

    /** Retire les véhicules qu'une synchronisation complète n'a pas revus (supprimés du parc). Renvoie leur nombre. */
    int retirerNonVusDepuis(Instant debut);

    long compter();

    /**
     * Véhicules dont la plaque (sans ponctuation), la marque ou le modèle contient {@code texte} ; tous si
     * {@code texte} est vide. Plaques triées, {@code limite} au plus.
     */
    List<VehiculeDuParc> rechercher(String texte, int limite);

    /** Véhicule {@code yangoCarId} de la copie locale, avec ses chauffeurs. */
    Optional<VehiculeDuParc> parId(String yangoCarId);

    /** Véhicule dont la plaque, sans espaces ni ponctuation, est {@code immatriculationNormalisee}. */
    Optional<VehiculeParcYango> parImmatriculation(String immatriculationNormalisee);
}
