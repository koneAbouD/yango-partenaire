package ci.tmk.partenaire.application.usecases.chauffeur;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.chauffeur.ChangementVehicule;
import ci.tmk.partenaire.application.domain.chauffeur.FicheChauffeur;
import ci.tmk.partenaire.application.domain.chauffeur.FiltreChauffeurs;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.chauffeur.Vehicule;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import org.springframework.transaction.annotation.Transactional;

public class GetChauffeursUseCase {

    private final ChauffeurRepository chauffeurs;

    public GetChauffeursUseCase(ChauffeurRepository chauffeurs) {
        this.chauffeurs = chauffeurs;
    }

    @Transactional(readOnly = true)
    public FicheChauffeur parId(UUID id) {
        return chauffeurs.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Chauffeur", id));
    }

    @Transactional(readOnly = true)
    public Optional<FicheChauffeur> parTelephone(String telephone) {
        String normalise = Telephones.normaliser(telephone);
        return normalise == null ? Optional.empty() : chauffeurs.findByTelephone(normalise);
    }

    /** Véhicule lié chez Yango, vide si le chauffeur n'en a pas. */
    @Transactional(readOnly = true)
    public Optional<Vehicule> vehicule(UUID chauffeurId) {
        return chauffeurs.vehiculeDe(chauffeurId);
    }

    /** Changements de véhicule, du plus récent au plus ancien. */
    @Transactional(readOnly = true)
    public List<ChangementVehicule> changementsVehicule(UUID chauffeurId, int limite) {
        return chauffeurs.changementsVehicule(chauffeurId, limite);
    }

    @Transactional(readOnly = true)
    public List<FicheChauffeur> rechercher(FiltreChauffeurs filtre) {
        return chauffeurs.rechercher(filtre);
    }
}
