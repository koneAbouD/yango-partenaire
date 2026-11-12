package ci.tmk.partenaire.application.ports.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne;

/** Règles de promotion (section 5.3) et consommation de leur budget. */
public interface PromotionRepository {

    List<RegleCampagne> findAll();

    List<RegleCampagne> actives();

    Optional<RegleCampagne> findById(UUID id);

    boolean codeExiste(String code);

    void inserer(RegleCampagne regle, String definitionJson, String creePar);

    void modifier(RegleCampagne regle, String definitionJson);

    void activer(UUID id, boolean actif);

    /**
     * Consomme {@code montant} sur le budget en une seule instruction conditionnelle : deux attributions
     * concurrentes ne peuvent pas dépasser {@code budget_max} (scénario 8).
     *
     * @return {@code false} si le budget restant est insuffisant
     */
    boolean consommerBudget(UUID id, long montant);

    void libererBudget(UUID id, long montant);

    boolean dejaEvaluee(UUID regleId, String periode);

    void enregistrerEvaluation(UUID regleId, String periode, int attribuees);
}
