package ci.tmk.partenaire.infrastructure.config.properties;

import java.math.BigDecimal;
import java.time.Duration;

import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Prospection (section 6). Les secrets de chiffrement et d'empreinte viennent de l'environnement.
 *
 * @param workRuleBienvenue règle de travail « bienvenue » affectée aux profils créés (vide = règle par défaut du parc)
 * @param delaiModification délai, après la réception du dossier, pendant lequel le prospecteur peut modifier le
 *                          chauffeur (ADR 0026) ; la gestion n'en a pas
 */
@ConfigurationProperties(prefix = "prospection")
public record ProspectionProperties(
        String cleChiffrement,
        String cleEmpreinte,
        @DefaultValue("") String workRuleBienvenue,
        @DefaultValue("0") String limiteSolde,
        @DefaultValue("./data/documents") String repertoireDocuments,
        @DefaultValue("5242880") int tailleMaxDocumentOctets,
        @DefaultValue("0.3") BigDecimal tauxActivationAlerte,
        @DefaultValue("15m") Duration delaiModification,
        @DefaultValue AntiFraude antiFraude) {

    public record AntiFraude(@DefaultValue("5") int rafaleParHeure, @DefaultValue("3") int dossiersMemePosition,
                             @DefaultValue("0.0003") BigDecimal ecartPositionDegres) {
    }

    public ParametresProspection versDomaine() {
        return new ParametresProspection(workRuleBienvenue, limiteSolde, antiFraude.rafaleParHeure(),
                antiFraude.dossiersMemePosition(), antiFraude.ecartPositionDegres(), tauxActivationAlerte,
                tailleMaxDocumentOctets);
    }
}
