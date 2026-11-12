package ci.tmk.partenaire.application.ports.persistence;

import java.util.List;
import java.util.Optional;

import ci.tmk.partenaire.application.domain.fidelite.ParametresNiveau;

public interface NiveauFideliteRepository {

    Optional<ParametresNiveau> findByCode(String code);

    List<ParametresNiveau> findAll();

    void modifier(ParametresNiveau niveau);
}
