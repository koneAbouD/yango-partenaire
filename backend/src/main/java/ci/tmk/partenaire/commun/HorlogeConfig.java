package ci.tmk.partenaire.commun;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HorlogeConfig {

    /** Fuseau horaire métier (section 1) : toutes les dates « du jour » sont calculées à Abidjan. */
    public static final ZoneId FUSEAU_METIER = ZoneId.of("Africa/Abidjan");

    @Bean
    Clock horloge() {
        return Clock.system(FUSEAU_METIER);
    }
}
