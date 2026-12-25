package ci.tmk.partenaire.application.ports.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.prospection.Prospecteur;

public interface ProspecteurRepository {

    void inserer(Prospecteur prospecteur);

    Optional<Prospecteur> findById(UUID id);

    Optional<Prospecteur> findByTelephone(String telephone);

    List<Prospecteur> findAll();

    /** Prospecteur qui est aussi chauffeur : son numéro suit celui de la fiche chauffeur (ADR 0037). */
    void modifierTelephone(UUID id, String telephone);

    void modifierCreationDirecte(UUID id, boolean actif);

    /** Prospecteurs ayant au moins un chauffeur créé ou déclaré frauduleux. */
    List<UUID> avecChauffeursApportes();
}
