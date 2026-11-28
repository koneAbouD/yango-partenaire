package ci.tmk.partenaire.infrastructure.config.properties;

import java.math.BigDecimal;

import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Modèles de fidélité (section 5.1) : valeurs d'exemple du cahier des charges, à calibrer. */
@ConfigurationProperties(prefix = "fidelite")
public record FideliteProperties(
        @DefaultValue Points points,
        @DefaultValue Cashback cashback,
        @DefaultValue Parrainage parrainage,
        @DefaultValue("30") int joursBienvenue,
        @DefaultValue("5000") long seuilVersementAuto,
        @DefaultValue("") String workRuleStandard) {

    public record Points(@DefaultValue("1") int parCourse, @DefaultValue("20") int remboursementALHeure,
                         @DefaultValue("500") int parEchange, @DefaultValue("2500") long valeurEchange) {
    }

    public record Cashback(@DefaultValue("0.02") BigDecimal taux, @DefaultValue("1000") long plafondMensuel) {
    }

    public record Parrainage(@DefaultValue("50") int courses, @DefaultValue("30") int jours,
                             @DefaultValue("2000") long prime) {
    }

    public ParametresFidelite versDomaine() {
        return new ParametresFidelite(points.parCourse(), points.remboursementALHeure(), points.parEchange(),
                points.valeurEchange(), cashback.taux(), cashback.plafondMensuel(), parrainage.courses(),
                parrainage.jours(), parrainage.prime(), joursBienvenue, seuilVersementAuto, workRuleStandard);
    }
}
