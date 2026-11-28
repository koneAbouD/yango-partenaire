package ci.tmk.partenaire.infrastructure.config;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

import ci.tmk.partenaire.application.domain.common.Saisies;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StringDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Toute chaîne reçue en JSON est nettoyée avant d'atteindre un contrôleur (ADR 0020) : caractères de contrôle et
 * invisibles retirés, espaces répétés réduits, blancs de bord ôtés. Les mots de passe passent tels quels.
 */
@Configuration
class SaisieJacksonConfig {

    /** Champs jamais retouchés : un espace peut faire partie d'un mot de passe. */
    private static final Set<String> INTACTS = Set.of("motdepasse", "password");

    @Bean
    Jackson2ObjectMapperBuilderCustomizer nettoyageDesSaisies() {
        return builder -> builder.modulesToInstall(modules -> {
            SimpleModule module = new SimpleModule("nettoyage-saisies");
            module.addDeserializer(String.class, new ChaineNettoyee());
            modules.add(module);
        });
    }

    static final class ChaineNettoyee extends StringDeserializer {

        @Override
        public String deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            String valeur = super.deserialize(p, ctxt);
            String champ = p.currentName();
            if (champ != null && INTACTS.contains(champ.toLowerCase(Locale.ROOT))) {
                return valeur;
            }
            return Saisies.nettoyer(valeur);
        }
    }
}
