package ci.tmk.partenaire.chauffeur;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ChauffeurService {

    FicheChauffeur lire(UUID chauffeurId);

    Optional<FicheChauffeur> parTelephone(String telephone);

    List<FicheChauffeur> rechercher(FiltreChauffeurs filtre);

    /** Correspondance {@code yango_driver_id → id interne} pour les identifiants connus. */
    Map<String, UUID> idsParYangoDriverId(Collection<String> yangoDriverIds);

    /** Plafond personnalisé ({@code null} = plafond du niveau) et autorisation de retenue (section 4.2). */
    FicheChauffeur modifierCredit(UUID chauffeurId, Long plafondPersonnalise, boolean retenueAutorisee, String par);
}
