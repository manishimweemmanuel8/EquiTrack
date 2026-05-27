package rw.equitrack.assetcore.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class JsonSchemaValidationService {

	private final JsonSchemaFactory factory =
			JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);

	private final ConcurrentMap<String, JsonSchema> cache = new ConcurrentHashMap<>();

	public void validate(UUID templateId, int templateVersion, JsonNode schema, JsonNode payload) {
		String key = templateId + ":" + templateVersion;
		JsonSchema compiled = cache.computeIfAbsent(key, k -> factory.getSchema(schema));
		Set<ValidationMessage> errors = compiled.validate(payload);
		if (!errors.isEmpty()) {
			List<String> violations = errors.stream().map(ValidationMessage::getMessage).toList();
			throw new SchemaValidationException(violations);
		}
	}
}
