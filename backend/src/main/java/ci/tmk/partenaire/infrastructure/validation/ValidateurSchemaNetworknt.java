package ci.tmk.partenaire.infrastructure.validation;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import ci.tmk.partenaire.application.ports.validation.ValidateurSchema;
import com.networknt.schema.InputFormat;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import org.springframework.stereotype.Component;

/** Schémas JSON (draft 2020-12) lus dans {@code classpath:schemas/<nom>.schema.json}. */
@Component
class ValidateurSchemaNetworknt implements ValidateurSchema {

    private final JsonSchemaFactory fabrique = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
    private final Map<String, JsonSchema> schemas = new ConcurrentHashMap<>();

    @Override
    public List<String> valider(String schema, String json) {
        JsonSchema compile = schemas.computeIfAbsent(schema, nom -> fabrique.getSchema(
                ValidateurSchemaNetworknt.class.getResourceAsStream("/schemas/" + nom + ".schema.json")));
        return compile.validate(json, InputFormat.JSON).stream().map(ValidationMessage::getMessage).sorted().toList();
    }
}
