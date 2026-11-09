package ci.tmk.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import ci.tmk.partenaire.support.TestIntegration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Exporte l'OpenAPI dans {@code docs/openapi.json} à chaque build : source du client Flutter
 * ({@code mobile/packages/api_client}). Le fichier doit être commité avec les changements d'API.
 */
@AutoConfigureMockMvc
class OpenApiExportIT extends TestIntegration {

    @Autowired
    MockMvc mvc;

    @Test
    void exporterLOpenApi() throws Exception {
        String json = mvc.perform(get("/v3/api-docs")).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        var arbre = mapper.readTree(json);
        assertThat(arbre.path("paths").has("/api/v1/avances")).isTrue();
        Path cible = Path.of("..", "docs", "openapi.json");
        if (Files.isDirectory(cible.getParent())) {
            Files.writeString(cible, mapper.writeValueAsString(arbre) + "\n");
        }
    }
}
