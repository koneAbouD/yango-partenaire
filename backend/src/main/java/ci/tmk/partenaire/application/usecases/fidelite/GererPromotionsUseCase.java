package ci.tmk.partenaire.application.usecases.fidelite;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import ci.tmk.partenaire.application.domain.fidelite.DefinitionRegle;
import ci.tmk.partenaire.application.domain.fidelite.RegleCampagne;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.exception.RessourceIntrouvableException;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.PromotionRepository;
import ci.tmk.partenaire.application.ports.validation.ValidateurSchema;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de promotion configurables sans développement (section 5.3). La définition JSON est validée par le
 * schéma {@code regle-promotion} puis par les règles de cohérence (dates, budget déjà consommé).
 */
public class GererPromotionsUseCase {

    static final String SCHEMA = "regle-promotion";

    private final PromotionRepository promotions;
    private final ValidateurSchema validateur;
    private final AuditRepository audit;
    private final ObjectMapper mapper;

    public GererPromotionsUseCase(PromotionRepository promotions, ValidateurSchema validateur, AuditRepository audit,
                                  ObjectMapper mapper) {
        this.promotions = promotions;
        this.validateur = validateur;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<RegleCampagne> lister() {
        return promotions.findAll();
    }

    @Transactional(readOnly = true)
    public RegleCampagne lire(UUID id) {
        return promotions.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Promotion", id));
    }

    @Transactional
    public RegleCampagne creer(String code, String libelle, String definitionJson, String par) {
        if (code == null || !code.matches("[A-Z0-9_-]{3,50}")) {
            throw new ExceptionMetier("CODE_INVALIDE", "Code attendu : 3 à 50 caractères A-Z, 0-9, _ ou -");
        }
        if (promotions.codeExiste(code)) {
            throw new ExceptionMetier("CODE_EXISTANT", "Une promotion porte déjà le code " + code);
        }
        DefinitionRegle definition = lireDefinition(definitionJson);
        RegleCampagne regle = definition.regle(UUID.randomUUID(), code, exigerLibelle(libelle), 0, true);
        promotions.inserer(regle, normaliser(definition), par);
        audit.tracer(par, "PROMOTION_CREEE", entite(regle.id()), null, Map.of("code", code));
        return lire(regle.id());
    }

    @Transactional
    public RegleCampagne modifier(UUID id, String libelle, String definitionJson, String par) {
        RegleCampagne actuelle = lire(id);
        DefinitionRegle definition = lireDefinition(definitionJson);
        if (definition.budgetMax() != null && definition.budgetMax() < actuelle.budgetConsomme()) {
            throw new ExceptionMetier("BUDGET_INFERIEUR_CONSOMME", "Le budget ne peut pas être inférieur au montant "
                    + "déjà attribué (" + actuelle.budgetConsomme() + " FCFA)");
        }
        RegleCampagne regle = definition.regle(id, actuelle.code(), exigerLibelle(libelle), actuelle.budgetConsomme(),
                actuelle.actif());
        promotions.modifier(regle, normaliser(definition));
        audit.tracer(par, "PROMOTION_MODIFIEE", entite(id), actuelle.definition(), definition);
        return lire(id);
    }

    @Transactional
    public RegleCampagne activer(UUID id, boolean actif, String par) {
        RegleCampagne actuelle = lire(id);
        promotions.activer(id, actif);
        audit.tracer(par, actif ? "PROMOTION_ACTIVEE" : "PROMOTION_SUSPENDUE", entite(id),
                Map.of("actif", actuelle.actif()), Map.of("actif", actif));
        return lire(id);
    }

    private DefinitionRegle lireDefinition(String json) {
        List<String> erreurs = validateur.valider(SCHEMA, json == null ? "null" : json);
        if (!erreurs.isEmpty()) {
            throw new ExceptionMetier("REGLE_INVALIDE", "Règle non conforme : " + String.join(" ; ", erreurs));
        }
        DefinitionRegle definition;
        try {
            definition = mapper.readValue(json, DefinitionRegle.class);
        } catch (JsonProcessingException e) {
            throw new ExceptionMetier("REGLE_INVALIDE", "Règle illisible : " + e.getOriginalMessage());
        }
        var periode = definition.periode();
        if (periode.fin() != null && periode.fin().isBefore(periode.debut())) {
            throw new ExceptionMetier("REGLE_INVALIDE", "La fin de la période précède son début");
        }
        if (periode.recurrence() == RegleCampagne.Recurrence.PONCTUELLE && periode.fin() == null) {
            throw new ExceptionMetier("REGLE_INVALIDE", "Une promotion ponctuelle exige une date de fin");
        }
        var cible = definition.cible();
        boolean restreinte = (cible.niveaux() != null && !cible.niveaux().isEmpty())
                || (cible.chauffeurs() != null && !cible.chauffeurs().isEmpty()) || cible.nouveauxJours() != null;
        if (!cible.tous() && !restreinte) {
            throw new ExceptionMetier("REGLE_INVALIDE", "Cible vide : cocher « tous » ou préciser niveaux, "
                    + "chauffeurs ou ancienneté");
        }
        for (var c : definition.conditions()) {
            if ("entre".equals(c.operateur()) && c.valeurMax().compareTo(c.valeur()) < 0) {
                throw new ExceptionMetier("REGLE_INVALIDE", "Intervalle inversé pour " + c.metrique());
            }
        }
        return definition;
    }

    private String normaliser(DefinitionRegle definition) {
        try {
            return mapper.writeValueAsString(definition);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String exigerLibelle(String libelle) {
        if (libelle == null || libelle.isBlank() || libelle.length() > 200) {
            throw new ExceptionMetier("LIBELLE_INVALIDE", "Libellé obligatoire (200 caractères au plus)");
        }
        return libelle.trim();
    }

    private static String entite(UUID id) {
        return "regle_promotion:" + id;
    }
}
