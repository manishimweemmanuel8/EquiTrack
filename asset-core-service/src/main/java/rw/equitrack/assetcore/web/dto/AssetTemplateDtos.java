package rw.equitrack.assetcore.web.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.UUID;

public class AssetTemplateDtos {

	public record PublishRequest(
			@NotBlank String code,
			@NotNull JsonNode jsonSchema) {}

	public record TemplateResponse(
			UUID id,
			String code,
			Integer version,
			JsonNode jsonSchema,
			OffsetDateTime publishedAt) {}
}
