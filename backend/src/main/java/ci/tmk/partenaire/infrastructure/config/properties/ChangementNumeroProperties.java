package ci.tmk.partenaire.infrastructure.config.properties;

import java.time.Duration;

import ci.tmk.partenaire.application.domain.chauffeur.ParametresChangementNumero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code changement-numero} : délais et plafonds du changement de numéro d'un chauffeur (ADR 0037). */
@ConfigurationProperties(prefix = "changement-numero")
public record ChangementNumeroProperties(@DefaultValue("24h") Duration validite,
                                         @DefaultValue("30d") Duration entreChangements,
                                         @DefaultValue("24h") Duration blocageRecharge,
                                         @DefaultValue("5") int essaisMax,
                                         @DefaultValue("2m") Duration repriseApres,
                                         @DefaultValue("3") int demandesParJour,
                                         @DefaultValue("10") int tentativesMax) {

    public ParametresChangementNumero versDomaine() {
        return new ParametresChangementNumero(validite, entreChangements, blocageRecharge, essaisMax, repriseApres,
                demandesParJour, tentativesMax);
    }
}
