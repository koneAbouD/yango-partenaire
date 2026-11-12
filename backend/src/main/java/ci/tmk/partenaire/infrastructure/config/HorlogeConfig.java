package ci.tmk.partenaire.infrastructure.config;

import java.time.Clock;

import ci.tmk.partenaire.application.domain.common.Horaires;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class HorlogeConfig {

    @Bean
    Clock horloge() {
        return Clock.system(Horaires.FUSEAU_METIER);
    }
}
